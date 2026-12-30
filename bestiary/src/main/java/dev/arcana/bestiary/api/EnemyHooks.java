package dev.arcana.bestiary.api;

import dev.arcana.bestiary.engine.Herd;
import net.minecraft.server.level.ServerLevel;

import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/** What another mod may change about enemies; the perks mod does. */
public final class EnemyHooks {

    private static ToIntFunction<ServerLevel> mood = level -> 0;

    private static BiPredicate<ServerLevel, Herd> tame = (level, herd) -> false;

    private EnemyHooks() {
    }

    /** Whether a herd leaves players alone here, as long as they don't hurt it. */
    public static boolean isTame(ServerLevel level, Herd herd) {
        return tame.test(level, herd);
    }

    /** For one mod, while the game starts. */
    public static void setTame(BiPredicate<ServerLevel, Herd> herds) {
        tame = herds;
    }

    /** How the herds feel about each other here: 0 as usual, less = more hatred ({@code engine/Herd}). */
    public static int mood(ServerLevel level) {
        return mood.applyAsInt(level);
    }

    /** For one mod, while the game starts. */
    public static void setMood(ToIntFunction<ServerLevel> changed) {
        mood = changed;
    }
}
