package dev.arcana.perks.state;

import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.LinkedHashMap;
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

    private static final ResourceKey<DamageType> SPELL_BLAST =
            ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaStaves.id("spell_blast"));

    /** Who was hurt this tick, and whether anything but themselves did it. */
    private static final Map<ServerPlayer, Boolean> HURT = new LinkedHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_BLAST = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_BLINK = new WeakHashMap<>();

    private WhenHurt() {
    }

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player && taken > 0.0F) {
                HURT.merge(player, source.getEntity() != player, Boolean::logicalOr);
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
        hurt.forEach((player, byOthers) -> {
            if (!player.isAlive() || player.isRemoved()) {
                return;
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
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(SPELL_BLAST), player, player);
        // One puff instead of the usual cloud: it goes off in your face, and often.
        level.explode(player, source, rules, player.getX(), player.getY(0.5), player.getZ(), BLAST_RADIUS, false,
                Level.ExplosionInteraction.TNT, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION, WeightedList.of(),
                SoundEvents.GENERIC_EXPLODE);
    }

    /** Puts the player in a random free spot nearby, in the air if need be. Stays put if it finds none. */
    private static void blink(ServerPlayer player) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        Vec3 from = player.position();
        for (int i = 0; i < BLINK_TRIES; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            if (way.lengthSqr() < 1.0E-4) {
                continue;
            }
            Vec3 to = from.add(way.normalize().scale(BLINK_MIN + (BLINK_MAX - BLINK_MIN) * random.nextDouble()));
            BlockPos feet = BlockPos.containing(to);
            AABB body = player.getBoundingBox().move(to.subtract(from));
            if (!level.isInWorldBounds(feet) || !level.isLoaded(feet) || !level.noCollision(player, body)
                    || level.containsAnyLiquid(body)) {
                continue;
            }
            player.teleportTo(level, to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
            player.resetFallDistance();
            for (Vec3 at : new Vec3[]{from, to}) {
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.4F);
                level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 30, 0.3, 0.6, 0.3, 0.4);
            }
            return;
        }
    }
}
