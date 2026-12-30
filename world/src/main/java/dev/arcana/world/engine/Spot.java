package dev.arcana.world.engine;

/**
 * A place in a layer where something waits. Coordinates are the run's own (x from 0); {@code y} is the first free
 * block above the ground.
 *
 * @param index number of the spot in its layer, for remembering which are used up
 * @param seed  decides what exactly is there
 */
public record Spot(Kind kind, int index, int x, int y, int z, long seed) {
    public enum Kind {
        /** Ordinary enemies. */
        SMALL,
        /** Rarer and stronger ones. */
        BIG,
        /** A staff on a pedestal. */
        STAFF,
        /** A heart that raises the maximum health. */
        HEART,
        /** A flask of something on a pedestal. */
        FLASK
    }
}
