package dev.arcana.perks.state;

import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.perks.engine.FoeRules;
import dev.arcana.perks.engine.Perks;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Perks that a hit sets off: Short Fuse (a blast around you) and Startled Blink (you land somewhere else). They wait
 * for the end of the tick, so that nobody moves or blows up in the middle of the hit itself.
 */
public final class WhenHurt {

    private static final float BLAST_RADIUS = 4.0F;
    private static final int BLAST_WAIT = 2;
    private static final int BLINK_WAIT = 10;
    private static final double BLINK_MIN = 8.0;
    private static final double BLINK_MAX = 24.0;
    private static final int BLINK_TRIES = 40;

    /** Who was hurt this tick, and whether anything but themselves did it. */
    private static final Map<ServerPlayer, Boolean> HURT = new LinkedHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_BLAST = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_BLINK = new WeakHashMap<>();

    /** Someone hurt a player. @param shot what with, or null if not with a shot of ours */
    private record Grudge(ServerPlayer player, LivingEntity by, EnemyShot shot) {
    }

    private static final int MOST_GRUDGES = 40;
    private static final List<Grudge> GRUDGES = new ArrayList<>();
    private static final Map<ServerPlayer, Integer> LAST_LASH = new WeakHashMap<>();
    private static final DustParticleOptions LASH = new DustParticleOptions(0x8A3FD1, 1.2F);

    private WhenHurt() {
    }

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player && taken > 0.0F) {
                HURT.merge(player, source.getEntity() != player, Boolean::logicalOr);
                FoePerks.giveAway(player);
                if (source.getEntity() instanceof LivingEntity by && !(by instanceof Player) && GRUDGES.size() < MOST_GRUDGES) {
                    GRUDGES.add(new Grudge(player, by, source instanceof EnemyDamage.FromShot shot ? shot.shot() : null));
                }
            }
        });
    }

    /** Called once at the end of every tick. */
    public static void tick(MinecraftServer server) {
        if (HURT.isEmpty()) {
            return;
        }
        Map<ServerPlayer, Boolean> hurt = new LinkedHashMap<>(HURT);
        HURT.clear(); // a blast may hurt the next one
        int now = server.getTickCount();
        List<Grudge> grudges = List.copyOf(GRUDGES);
        GRUDGES.clear();
        grudges.forEach(g -> settle(g, now));
        hurt.forEach((player, byOthers) -> {
            if (!player.isAlive() || player.isRemoved()) {
                return;
            }
            if (byOthers) {
                Allies.hurt(player);
            }
            int fuses = Collections.frequency(PerkManager.taken(player), Perks.SHORT_FUSE.id());
            if (fuses > 0 && byOthers && ready(LAST_BLAST, player, now, BLAST_WAIT)) {
                blast(player, fuses);
            }
            if (PerkManager.has(player, Perks.STARTLED_BLINK) && ready(LAST_BLINK, player, now, BLINK_WAIT)) {
                blink(player);
            }
        });
    }

    /** Lashing Grudge and Return to Sender. */
    private static void settle(Grudge g, int now) {
        ServerPlayer player = g.player;
        if (!player.isAlive() || player.isRemoved() || !g.by.isAlive() || g.by.level() != player.level()) {
            return;
        }
        Vec3 from = player.getEyePosition().add(0.0, -0.4, 0.0);
        Vec3 to = g.by.getBoundingBox().getCenter();
        int returned = Collections.frequency(PerkManager.taken(player), Perks.RETURN_TO_SENDER.id());
        if (returned > 0 && g.shot != null) {
            Shots.fire(player, g.shot, from, to, FoeRules.returned(returned));
        }
        int lashes = Collections.frequency(PerkManager.taken(player), Perks.LASHING_GRUDGE.id());
        if (lashes > 0 && from.distanceTo(to) <= FoeRules.LASH_RANGE && player.hasLineOfSight(g.by)
                && ready(LAST_LASH, player, now, FoeRules.LASH_WAIT)) {
            ServerLevel level = player.level();
            for (double t = 0.05; t < 1.0; t += 0.05) {
                Vec3 at = from.lerp(to, t).add(0.0, Math.sin(t * Math.PI) * 0.8, 0.0);
                level.sendParticles(LASH, at.x, at.y, at.z, 2, 0.04, 0.04, 0.04, 0.0);
            }
            level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.6F);
            g.by.hurtServer(level, level.damageSources().indirectMagic(player, player), (float) FoeRules.lash(lashes));
        }
    }

    private static boolean ready(Map<ServerPlayer, Integer> last, ServerPlayer player, int now, int wait) {
        Integer before = last.get(player);
        if (before != null && now - before < wait) {
            return false;
        }
        last.put(player, now);
        return true;
    }

    /** Hurts and pushes everything around except players, and breaks blocks like a staff's blast. */
    private static void blast(ServerPlayer player, int copies) {
        ServerLevel level = player.level();
        ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion e, Entity entity) {
                return !(entity instanceof Player) && super.shouldDamageEntity(e, entity);
            }

            @Override
            public float getEntityDamageAmount(Explosion e, Entity entity, float exposure) {
                return super.getEntityDamageAmount(e, entity, exposure) * copies;
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return entity instanceof Player ? 0.0F : super.getKnockbackMultiplier(entity);
            }
        };
        DamageSource source = PerkBlasts.source(level, player);
        // One puff instead of the usual cloud: it goes off in your face, and often.
        level.explode(player, source, rules, player.getX(), player.getY(0.5), player.getZ(), BLAST_RADIUS, false,
                Level.ExplosionInteraction.TNT, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION, WeightedList.of(),
                SoundEvents.GENERIC_EXPLODE);
    }

    /** Puts the player in a random free spot nearby, in the air if need be. Stays put if it finds none. */
    private static void blink(ServerPlayer player) {
        RandomSource random = player.getRandom();
        Vec3 from = player.position();
        for (int i = 0; i < BLINK_TRIES; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            if (way.lengthSqr() < 1.0E-4) {
                continue;
            }
            if (hop(player, from.add(way.normalize().scale(BLINK_MIN + (BLINK_MAX - BLINK_MIN) * random.nextDouble())))) {
                return;
            }
        }
    }

    /** Puts the player there, if there is room for them. */
    static boolean hop(ServerPlayer player, Vec3 to) {
        ServerLevel level = player.level();
        Vec3 from = player.position();
        BlockPos feet = BlockPos.containing(to);
        AABB body = player.getBoundingBox().move(to.subtract(from));
        if (!level.isInWorldBounds(feet) || !level.isLoaded(feet) || !level.noCollision(player, body)
                || level.containsAnyLiquid(body)) {
            return false;
        }
        player.teleportTo(level, to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.resetFallDistance();
        for (Vec3 at : new Vec3[]{from, to}) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.4F);
            level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 30, 0.3, 0.6, 0.3, 0.4);
        }
        return true;
    }
}
