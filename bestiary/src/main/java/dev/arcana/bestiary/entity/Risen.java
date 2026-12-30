package dev.arcana.bestiary.entity;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Enemies that get up again after a spell killed them, weaker than before and on the players' side. */
public final class Risen {

    /** More than this many at a time: the oldest goes. */
    private static final int MOST = 8;
    private static final int STAYS = 1200;
    private static final double HEALTH = 0.4;

    /** Until which tick of its life a death counts. */
    private static final Map<ArcanaEnemy, Integer> HAUNTED = new WeakHashMap<>();
    private static final List<ArcanaEnemy> RISEN = new ArrayList<>();

    private Risen() {
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HAUNTED.clear();
            RISEN.clear();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((who, source) -> {
            if (who instanceof ArcanaEnemy enemy) {
                Integer until = HAUNTED.remove(enemy);
                if (until != null && enemy.tickCount <= until) {
                    rise(enemy);
                }
            }
        });
    }

    /** If it dies within this many ticks, or just has, it gets up again. */
    public static void haunt(ArcanaEnemy who, int ticks) {
        if (who.isFriend()) {
            return;
        }
        if (who.isDeadOrDying()) {
            rise(who);
        } else {
            HAUNTED.put(who, who.tickCount + ticks);
        }
    }

    private static void rise(ArcanaEnemy dead) {
        if (!(dead.level() instanceof ServerLevel level) || !(dead.getType().create(level, EntitySpawnReason.MOB_SUMMONED)
                instanceof ArcanaEnemy risen)) {
            return;
        }
        RISEN.removeIf(e -> e.isRemoved() || !e.isAlive());
        if (RISEN.size() >= MOST) {
            RISEN.removeFirst().discard();
        }
        risen.befriend(STAYS);
        risen.snapTo(dead.getX(), dead.getY(), dead.getZ(), dead.getYRot(), 0.0f);
        risen.setHealth((float) (risen.getMaxHealth() * HEALTH));
        level.addFreshEntity(risen);
        RISEN.add(risen);
        level.sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY(0.5), dead.getZ(), 16, 0.3, 0.4, 0.3, 0.03);
    }

    /** Whether it is one of them. */
    public static boolean isRisen(LivingEntity e) {
        return e instanceof ArcanaEnemy enemy && RISEN.contains(enemy);
    }
}
