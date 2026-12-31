package dev.arcana.bestiary.api;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The last fight of a run, for whoever builds the hall it is in. */
public final class BossFight {

    private static final double FINDS = 64.0;

    /** Once, when its death throes are over and it is gone. {@code home} is the middle of its hall, where it hung. */
    public static final Event<Defeated> DEFEATED = EventFactory.createArrayBacked(Defeated.class, listeners -> (level, boss, home) -> {
        for (Defeated listener : listeners) {
            listener.onDefeated(level, boss, home);
        }
    });

    @FunctionalInterface
    public interface Defeated {
        void onDefeated(ServerLevel level, Deepwright boss, Vec3 home);
    }

    private BossFight() {
    }

    /**
     * Hangs it up, busy with its work and beyond any harm, until {@link #wake}.
     *
     * @param home     where its middle is, and where it goes back to for its great attacks
     * @param strength 0 for the plain fight; what the players gathered to make the end harder
     */
    public static Deepwright place(ServerLevel level, Vec3 home, int strength) {
        Deepwright boss = BestiaryEntities.DEEPWRIGHT.create(level, EntitySpawnReason.EVENT);
        boss.settle(home, strength);
        level.addFreshEntity(boss);
        return boss;
    }

    /** Someone took what it was working on. Returns whether there was one asleep near there. */
    public static boolean wake(ServerLevel level, Vec3 near) {
        return level.getEntitiesOfClass(Deepwright.class, new AABB(near, near).inflate(FINDS), b -> b.isAlive() && !b.isAwake())
                .stream().min(Comparator.comparingDouble(b -> b.distanceToSqr(near))).map(b -> {
                    b.wake();
                    return true;
                }).orElse(false);
    }

    /** Takes every one of them out of this world, and what they have in the air. Returns how many there were. */
    public static int clear(ServerLevel level) {
        List<Deepwright> all = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (e instanceof Deepwright boss) {
                all.add(boss);
            }
        });
        Shots.stop(level, shooter -> shooter instanceof Deepwright);
        all.forEach(Deepwright::discard);
        return all.size();
    }
}
