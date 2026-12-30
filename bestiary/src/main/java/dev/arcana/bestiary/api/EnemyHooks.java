package dev.arcana.bestiary.api;

import net.minecraft.server.level.ServerLevel;

import java.util.function.ToIntFunction;

/** What another mod may change about enemies; the perks mod does. */
public final class EnemyHooks {

    private static ToIntFunction<ServerLevel> mood = level -> 0;

    private EnemyHooks() {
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
