package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.Brood;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Enemies that come out of other enemies ({@link Brood}). */
public final class Hatchlings {

    private static final double AROUND = 24.0;

    private Hatchlings() {
    }

    /** The Duskwing a Gloamwing spat out has arrived, unless there are plenty already. */
    static void duskwing(ServerLevel level, Vec3 at) {
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(at, at).inflate(AROUND),
                e -> e.kind() == EnemyType.DUSKWING && e.isAlive()).size();
        if (Brood.hatches(around)) {
            hatch(level, EnemyType.DUSKWING, at, Vec3.ZERO);
        }
    }

    /** What a Brood Bloat falls apart into, flung to all sides. */
    public static void litter(ServerLevel level, ArcanaEnemy mother) {
        Vec3 at = mother.getBoundingBox().getCenter();
        double turn = mother.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < Brood.LITTER; i++) {
            double way = turn + i * Math.PI * 2 / Brood.LITTER;
            Vec3 out = new Vec3(Math.cos(way), 0.0, Math.sin(way));
            hatch(level, EnemyType.BLIGHT_BLOAT, at.add(out.scale(0.5)),
                    out.scale(0.35).add(0.0, mother.getRandom().nextDouble() * 0.3, 0.0));
        }
    }

    private static void hatch(ServerLevel level, EnemyType kind, Vec3 at, Vec3 push) {
        ArcanaEnemy young = BestiaryEntities.of(kind).create(level, EntitySpawnReason.MOB_SUMMONED);
        if (young == null) {
            return;
        }
        young.snapTo(at.x, at.y - young.getBbHeight() / 2, at.z, young.getRandom().nextFloat() * 360.0f, 0.0f);
        young.setDeltaMovement(push);
        level.addFreshEntity(young);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.03);
    }
}
