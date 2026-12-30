package dev.arcana.bestiary.entity;

import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Finds the way through the air. Minecraft's own takes a point for reached from a block below it, and keeps a finished
 * path when it is asked for the same one again: a raider right under its goal would light its jetpack for a moment, call
 * that an arrival, and never leave the ground.
 */
final class AirNavigation extends FlyingPathNavigation {

    private static final float CLOSE = 0.5f;

    private final boolean jets;

    AirNavigation(ArcanaEnemy enemy, Level level) {
        super(enemy, level);
        this.jets = enemy.kind().jets();
    }

    @Override
    public boolean moveTo(double x, double y, double z, double speed) {
        // What hangs in the air may stop a block short; what would sink back has to get there.
        return moveTo(createPath(x, y, z, jets ? 0 : 1), speed);
    }

    @Override
    public boolean moveTo(Path to, double speed) {
        if (isDone()) {
            stop();
        }
        return super.moveTo(to, speed);
    }

    @Override
    public float getMaxVerticalDistanceToWaypoint() {
        return jets ? CLOSE : super.getMaxVerticalDistanceToWaypoint();
    }
}
