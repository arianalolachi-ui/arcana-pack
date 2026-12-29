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

    /** Same as in {@code dimension_type/descent.json}. */
    public static final int MIN_Y = -992;
    public static final int HEIGHT = 1056;
    public static final int MAX_Y = MIN_Y + HEIGHT;

    /** As many as Noita has. */
    public static final int LAYERS = LayerStyle.ALL.size();
    public static final int REST_HEIGHT = 32;

    /** Height of the ground in the starting area. */
    public static final int GROUND = 20;
    public static final int START_X = 24;
    public static final int START_Z = DEPTH / 2;

    private static final int[] TOPS = tops();

    private Descent() {
    }

    private static int[] tops() {
        int[] tops = new int[LAYERS + 1];
        for (int i = 0; i < LAYERS; i++) {
            tops[i + 1] = tops[i] - LayerStyle.ALL.get(i).height() - REST_HEIGHT;
        }
        return tops;
    }

    /** First y above the layer. */
    public static int layerTop(int layer) {
        return TOPS[layer];
    }

    public static int layerBottom(int layer) {
        return TOPS[layer] - LayerStyle.ALL.get(layer).height();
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
