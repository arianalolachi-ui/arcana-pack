package dev.arcana.perks.state;

import dev.arcana.staves.ArcanaStaves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Blasts that perks set off away from the player (gold, corpses). They never hurt players. A pile of gold or a crowd of
 * enemies can set off dozens at once, so they take turns: a few each tick, and beyond a limit they are dropped.
 */
public final class PerkBlasts {

    private static final int PER_TICK = 4;
    private static final int MOST_WAITING = 60;

    static final ResourceKey<DamageType> SPELL_BLAST =
            ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaStaves.id("spell_blast"));

    private record Blast(ServerLevel level, ServerPlayer owner, Vec3 at, double radius, double damage,
                         boolean digs) {

        void goOff() {
            ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
                @Override
                public boolean shouldDamageEntity(Explosion e, Entity entity) {
                    return !(entity instanceof Player) && distance(entity) < radius;
                }

                @Override
                public float getEntityDamageAmount(Explosion e, Entity entity, float seen) {
                    return (float) (damage * (1.0 - distance(entity) / radius) * seen);
                }

                @Override
                public float getKnockbackMultiplier(Entity entity) {
                    return entity instanceof Player ? 0.0F : super.getKnockbackMultiplier(entity);
                }
            };
            level.explode(owner, source(level, owner), rules, at.x, at.y, at.z, (float) radius, false,
                    digs ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION, WeightedList.of(),
                    SoundEvents.GENERIC_EXPLODE);
        }

        private double distance(Entity entity) {
            return Math.sqrt(entity.getBoundingBox().distanceToSqr(at));
        }
    }

    private static final Deque<Blast> WAITING = new ArrayDeque<>();

    private PerkBlasts() {
    }

    static void clear() {
        WAITING.clear();
    }

    /** @param damage at the centre, in our points; it falls off evenly to nothing at the radius */
    static void add(ServerLevel level, ServerPlayer owner, Vec3 at, double radius, double damage) {
        add(level, owner, at, radius, damage, true);
    }

    /** @param digs whether it breaks blocks */
    static void add(ServerLevel level, ServerPlayer owner, Vec3 at, double radius, double damage, boolean digs) {
        if (WAITING.size() < MOST_WAITING) {
            WAITING.add(new Blast(level, owner, at, radius, damage, digs));
        }
    }

    public static void tick() {
        for (int i = 0; i < PER_TICK && !WAITING.isEmpty(); i++) {
            WAITING.remove().goOff();
        }
    }

    static DamageSource source(ServerLevel level, ServerPlayer owner) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SPELL_BLAST),
                owner, owner);
    }
}
