package dev.arcana.world.engine;

/**
 * The fixed frame of a run, in blocks. As in Noita the order and size of the layers never change; what is inside them
 * comes from the run's seed. Runs lie side by side in one dimension, {@link #RUN_SPACING} apart along x. Inside a run,
 * x goes from 0 to {@link #WIDTH}, z from 0 to {@link #DEPTH}: long and shallow, so the side-on layout stays readable.
 */
public final class Descent {

    public static final int RUN_SPACING = 1024;
    public static final int WIDTH = 160;
    public static final int DEPTH = 64;
    /** Thickness of the unbreakable rim. */
    public static final int RIM = 4;

    public static final int MIN_Y = -256;
    public static final int HEIGHT = 320;
    public static final int MAX_Y = MIN_Y + HEIGHT;

    /** Layers so far. Noita has seven; add height to the dimension when adding more. */
    public static final int LAYERS = 2;
    public static final int LAYER_HEIGHT = 80;
    public static final int REST_HEIGHT = 32;

    /** Height of the ground in the starting area. */
    public static final int GROUND = 20;
    public static final int START_X = 24;
    public static final int START_Z = DEPTH / 2;

    private Descent() {
    }

    /** First y above the layer. */
    public static int layerTop(int layer) {
        return -layer * (LAYER_HEIGHT + REST_HEIGHT);
    }

    public static int layerBottom(int layer) {
        return layerTop(layer) - LAYER_HEIGHT;
    }

    /** First y above the block of the rest room that follows the layer. */
    public static int restTop(int layer) {
        return layerBottom(layer);
    }

    public static int restBottom(int layer) {
        return restTop(layer) - REST_HEIGHT;
    }

    /** Which run a world x belongs to; -1 for none. */
    public static int slotAt(int worldX) {
        return worldX < 0 || worldX % RUN_SPACING >= WIDTH ? -1 : worldX / RUN_SPACING;
    }

    public static int originX(int slot) {
        return slot * RUN_SPACING;
    }

    /** The first run of a world has the world's own seed, so typing a seed when making a world picks the run. */
    public static long runSeed(long worldSeed, int slot) {
        return slot == 0 ? worldSeed : Rand.mix(worldSeed, slot);
    }
}
