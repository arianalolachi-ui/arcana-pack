package dev.arcana.bestiary.api;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Those who come when someone damages a rest room, for whoever watches over the rooms. */
public final class Guardians {

    /** Once for each that is killed. */
    public static final Event<Defeated> DEFEATED = EventFactory.createArrayBacked(Defeated.class, listeners -> (level, guardian, enraged, at) -> {
        for (Defeated listener : listeners) {
            listener.onDefeated(level, guardian, enraged, at);
        }
    });

    @FunctionalInterface
    public interface Defeated {
        /** @param enraged whether it was the stronger one */
        void onDefeated(ServerLevel level, ArcanaEnemy guardian, boolean enraged, Vec3 at);
    }

    private Guardians() {
    }

    /**
     * A whirl of light for three seconds, then it is there.
     *
     * @param at      the middle of its body
     * @param enraged the stronger one, for those who have killed too many of the others
     */
    public static ArcanaEnemy send(ServerLevel level, Vec3 at, boolean enraged) {
        ArcanaEnemy guardian = BestiaryEntities.of(enraged ? EnemyType.WROTH_KEEPER : EnemyType.KEEPER).create(level, EntitySpawnReason.EVENT);
        guardian.snapTo(at.x, at.y - guardian.getBbHeight() / 2, at.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        guardian.arrive();
        level.addFreshEntity(guardian);
        return guardian;
    }

    /** Those that are here fight for the players from now on. Returns how many that were. */
    public static int pacify(ServerLevel level) {
        List<ArcanaEnemy> all = all(level);
        all.forEach(guardian -> guardian.befriend(0));
        return all.size();
    }

    /** Takes them out of this world, and what they have in the air. Returns how many there were. */
    public static int clear(ServerLevel level) {
        List<ArcanaEnemy> all = all(level);
        Shots.stop(level, shooter -> shooter instanceof ArcanaEnemy enemy && enemy.kind().guards());
        all.forEach(ArcanaEnemy::discard);
        return all.size();
    }

    private static List<ArcanaEnemy> all(ServerLevel level) {
        List<ArcanaEnemy> all = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (e instanceof ArcanaEnemy enemy && enemy.kind().guards()) {
                all.add(enemy);
            }
        });
        return all;
    }
}
