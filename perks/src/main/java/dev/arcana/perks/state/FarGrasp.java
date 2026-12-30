package dev.arcana.perks.state;

import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.rules.Kick;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Far Grasp perk: the kick no longer shoves. It picks up the loose thing you look at, from afar, and holds it in
 * front of you; the next kick throws it. Loose things are what a kick could send flying, apart from creatures.
 */
public final class FarGrasp {

    private static final double REACH = 12.0;
    /** Cosine of how far beside your look a thing can be, about 15 degrees. */
    private static final double AIM = 0.966;
    /** Or this far, in blocks, which matters for what is close. */
    private static final double BESIDE = 1.0;
    private static final double HOLD = 2.6;
    /** It slips away when something keeps it this far off. */
    private static final double SLIPS = REACH + 4.0;
    private static final double PULL = 0.35;
    private static final double MAX_PULL = 1.2;
    private static final double THROW = 1.4;
    /** Heavy Boots throw harder. */
    private static final double THROW_PER_BOOTS = 0.8;
    private static final int PICKUP_DELAY = 15;
    private static final int DRAW_TICKS = 2;
    private static final DustParticleOptions THREAD = new DustParticleOptions(0x8FD8FF, 0.6F);

    /** Something that can be held. */
    private interface Grip {
        /** Where it is, or null once it is gone. */
        Vec3 at();

        void move(Vec3 velocity);
    }

    private record Thing(ServerLevel level, Entity entity) implements Grip {
        @Override
        public Vec3 at() {
            return entity.isAlive() && entity.level() == level ? entity.getBoundingBox().getCenter() : null;
        }

        @Override
        public void move(Vec3 velocity) {
            entity.setDeltaMovement(velocity);
            entity.resetFallDistance();
            entity.needsSync = true;
            entity.syncVelocity = true;
            if (entity instanceof ItemEntity item) {
                item.setPickUpDelay(PICKUP_DELAY); // hold it, don't pocket it
            }
        }
    }

    /** A staff's bomb is not an entity: it is known by where it was last. */
    private static final class Bomb implements Grip {
        private static final double MOVES = 2.5;
        private final ServerLevel level;
        private Vec3 last;

        private Bomb(ServerLevel level, Vec3 at) {
            this.level = level;
            this.last = at;
        }

        @Override
        public Vec3 at() {
            Vec3 now = CastManager.bombs(level).stream().filter(p -> p.distanceToSqr(last) < MOVES * MOVES)
                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(last))).orElse(null);
            last = now == null ? last : now;
            return now;
        }

        @Override
        public void move(Vec3 velocity) {
            CastManager.kickBombs(level, last, 0.1, velocity);
        }
    }

    private static final Map<ServerPlayer, Grip> HELD = new WeakHashMap<>();

    private FarGrasp() {
    }

    static void clear() {
        HELD.clear();
    }

    public static boolean holds(ServerPlayer player) {
        return HELD.containsKey(player);
    }

    /** Takes over the kick of a player with the perk. */
    public static boolean kick(ServerPlayer player) {
        if (!PerkManager.has(player, Perks.FAR_GRASP)) {
            return false;
        }
        Grip held = HELD.remove(player);
        if (held != null && held.at() != null) {
            int boots = Collections.frequency(PerkManager.taken(player), Perks.HEAVY_BOOTS.id());
            held.move(player.getLookAngle().scale(THROW + THROW_PER_BOOTS * boots));
            if (held instanceof Thing thing && thing.entity() instanceof ItemEntity item) {
                SkyBeam.thrown(item);
            }
            sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8F);
            return true;
        }
        Grip found = aimedAt(player);
        if (found != null) {
            HELD.put(player, found);
        }
        sound(player, found == null ? SoundEvents.PLAYER_ATTACK_NODAMAGE : SoundEvents.ENDER_EYE_LAUNCH, 0.7F);
        return true;
    }

    /** One tick of everything that is being held. */
    public static void tick(int now) {
        for (Iterator<Map.Entry<ServerPlayer, Grip>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<ServerPlayer, Grip> e = it.next();
            ServerPlayer player = e.getKey();
            Vec3 at = e.getValue().at();
            Vec3 eye = player.getEyePosition();
            if (at == null || !player.isAlive() || player.isRemoved() || at.distanceTo(eye) > SLIPS
                    || !PerkManager.has(player, Perks.FAR_GRASP)) {
                it.remove();
                continue;
            }
            Vec3 way = eye.add(player.getLookAngle().scale(HOLD)).subtract(at).scale(PULL);
            e.getValue().move(way.length() > MAX_PULL ? way.normalize().scale(MAX_PULL) : way);
            if (now % DRAW_TICKS == 0) {
                player.level().sendParticles(THREAD, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0.0);
            }
        }
    }

    /** The loose thing closest to the middle of the player's view, in reach and in sight. */
    private static Grip aimedAt(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        List<Grip> loose = new ArrayList<>();
        for (Entity e : level.getEntities(player, new AABB(eye, eye).inflate(REACH), e -> e.isAlive() && Kick.isLoose(e)
                && e.getRootVehicle() != player.getRootVehicle())) {
            loose.add(new Thing(level, e));
        }
        CastManager.bombs(level).forEach(at -> loose.add(new Bomb(level, at)));
        Vec3 look = player.getLookAngle();
        Grip best = null;
        double bestAim = 0.0;
        for (Grip grip : loose) {
            Vec3 way = grip.at().subtract(eye);
            double aim = way.normalize().dot(look);
            boolean aimedAt = aim > AIM || way.subtract(look.scale(way.dot(look))).length() < BESIDE;
            if (way.length() <= REACH && aimedAt && aim > bestAim && level.clip(new ClipContext(eye, grip.at(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
                best = grip;
                bestAim = aim;
            }
        }
        return best;
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.7F, pitch);
    }
}
