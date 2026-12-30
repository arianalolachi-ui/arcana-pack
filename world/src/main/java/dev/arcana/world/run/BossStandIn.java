package dev.arcana.world.run;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Something to beat at the bottom until the bestiary has its boss: a Treadhulk that hangs there asleep. It has the same calls
 * as the boss will have ({@code bestiary.api.BossFight}), so that only {@link Ending} has to change.
 */
final class BossStandIn {

    interface Defeated {
        void defeated(ServerLevel level, Vec3 home);
    }

    private static final String TAG = "arcana_last_one";

    private BossStandIn() {
    }

    static void onDefeat(Defeated then) {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity.entityTags().contains(TAG) && entity.level() instanceof ServerLevel level) {
                then.defeated(level, entity.position());
            }
        });
    }

    static void place(ServerLevel level, Vec3 home) {
        ArcanaEnemy boss = BestiaryEntities.of(EnemyType.TREADHULK).create(level, EntitySpawnReason.STRUCTURE);
        boss.snapTo(home.x, home.y, home.z, 90, 0);
        boss.addTag(TAG);
        boss.setNoAi(true);
        boss.setPermanentlyInvulnerable(true);
        boss.setNoGravity(true);
        boss.setPersistenceRequired();
        level.addFreshEntity(boss);
    }

    static boolean wake(ServerLevel level, Vec3 near) {
        for (ArcanaEnemy boss : level.getEntitiesOfClass(ArcanaEnemy.class, AABB.ofSize(near, 64, 64, 64),
                e -> e.entityTags().contains(TAG) && e.isInvulnerable())) {
            boss.setNoAi(false);
            boss.setPermanentlyInvulnerable(false);
            boss.setNoGravity(false);
            return true;
        }
        return false;
    }
}
