package dev.arcana.world.engine;

/**
 * The fixed frame of a run, in blocks. As in Noita the order and size of the layers never change; what is inside them
 * comes from the run's seed. Inside a run, x goes from 0 to {@link #WIDTH}, z from 0 to {@link #DEPTH}: long and shallow,
 * so the side-on layout stays readable.
 *
 * <p>All runs are in one dimension. Each has a strip of its own, {@link #RUN_SPACING} apart along z. Along x, a strip has
 * room for any number of parallel worlds, {@link #WORLD_SPACING} apart: 0 is the main one, those below it lie to its left,
 * those above to its right. Between them stands a wall of cursed rock: the gap, and the rim on either side of it.
 */
public final class Descent {

    public static final int RUN_SPACING = 1024;
    /** The gap between two worlds is inside the wall between them. */
    public static final int WORLD_SPACING = 192;
    /** How far from the cursed rock it still hurts. */
    public static final double CURSE_REACH = 2.0;
    /** The world every run starts in. */
    public static final int MAIN_WORLD = 0;
    public static final int WIDTH = 160;
    public static final int DEPTH = 64;
    /** Thickness of the unbreakable rim. */
    public static final int RIM = 4;

    /** Same as in {@code dimension_type/descent.json}. */
    public static final int MIN_Y = -1088;
    public static final int HEIGHT = 1152;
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

    /** Which run a place in the dimension belongs to, by its z; -1 for none. */
    public static int slotAt(int z) {
        return z < 0 || z % RUN_SPACING >= DEPTH ? -1 : z / RUN_SPACING;
    }

    /** Which world of its run, by its x. The gap to the right of a world counts as part of it, see {@link #inGap}. */
    public static int worldAt(int x) {
        return Math.floorDiv(x, WORLD_SPACING);
    }

    /** Whether this x is between two worlds. */
    public static boolean inGap(int x) {
        return Math.floorMod(x, WORLD_SPACING) >= WIDTH;
    }

    /** Whether the wall between two worlds hurts here, at whatever height: inside it and close to it. */
    public static boolean cursed(double x) {
        double inside = x - originX(worldAt((int) Math.floor(x)));
        return inside < RIM + CURSE_REACH || inside > WIDTH - RIM - CURSE_REACH;
    }

    public static int originX(int world) {
        return world * WORLD_SPACING;
    }

    public static int originZ(int slot) {
        return slot * RUN_SPACING;
    }

    /** The first run has the seed the player typed when making the Minecraft world, so typing one picks the run. */
    public static long runSeed(long levelSeed, int slot) {
        return slot == 0 ? levelSeed : Rand.mix(levelSeed, slot);
    }

    /** What the contents of one world of a run come from. The main world has the run's own seed. */
    public static long worldSeed(long runSeed, int world) {
        return world == MAIN_WORLD ? runSeed : Rand.mix(runSeed, 1_000_000L + world);
    }
}
