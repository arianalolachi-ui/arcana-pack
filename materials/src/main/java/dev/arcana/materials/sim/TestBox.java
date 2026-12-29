package dev.arcana.materials.sim;

/**
 * What goes into a test box ({@code /arcana testbox}): a closed room, wide and tall but shallow by default (the 2.5D
 * layout of DESIGN 7). The same layouts feed the game, the self-test and the benchmark, so their numbers compare.
 *
 * <p>Coordinates count from the room's lower corner: x across, y up, z into the depth.
 */
public enum TestBox {
    /** Oil, water and sand stacked the wrong way up over an air gap: everything has to change places. */
    LAYERS,
    /** Loose sand draining through a floor with holes. */
    SAND,
    /** The same with water. */
    WATER,
    /** Oil draining through a floor with holes onto a fire. */
    FIRE,
    /** Molten rock and water draining side by side into the same room. */
    LAVA,
    /** Black powder draining through a floor with holes onto a fire. */
    POWDER,
    /** Acid eating its way through a floor of stone, and what is under it. */
    ACID;

    public static final int MIN_SIZE = 8;
    public static final int MAX_SIZE = 64;
    public static final int DEFAULT_SIZE = 24;
    public static final int DEFAULT_DEPTH = 16;

    private static final int HOLE_EVERY = 8;
    private static final int HOLE_WIDTH = 2;

    /** The material at a cell of a room {@code w} wide, {@code h} high and {@code d} deep. */
    public Material cell(int x, int y, int z, int w, int h, int d) {
        int shelf = h / 2;
        if (this == LAYERS) {
            int band = Math.max(1, h / 6);
            int from = h / 4;
            if (y < from || y >= from + 3 * band) {
                return Material.AIR;
            }
            return switch ((y - from) / band) {
                case 0 -> Material.OIL;
                case 1 -> Material.WATER;
                default -> Material.SAND;
            };
        }
        if (y == shelf) {
            boolean hole = x % HOLE_EVERY >= HOLE_EVERY / 2 - 1 && x % HOLE_EVERY < HOLE_EVERY / 2 - 1 + HOLE_WIDTH
                    && z % HOLE_EVERY >= HOLE_EVERY / 2 - 1 && z % HOLE_EVERY < HOLE_EVERY / 2 - 1 + HOLE_WIDTH;
            return hole ? Material.AIR : Material.EARTH;
        }
        if ((this == FIRE || this == POWDER) && y == 0) {
            return Material.FLAME;
        }
        if (y < shelf || y >= h - h / 8) {
            return Material.AIR;
        }
        // Six cells in ten: loose enough that most of them really move, instead of falling as one block.
        if (scatter(x, y, z) % 10 >= 6) {
            return Material.AIR;
        }
        return switch (this) {
            case SAND -> Material.SAND;
            case WATER -> Material.WATER;
            case FIRE -> Material.OIL;
            case POWDER -> Material.GUNPOWDER;
            case ACID -> Material.ACID;
            default -> x < w / 2 ? Material.LAVA : Material.WATER;
        };
    }

    private static int scatter(int x, int y, int z) {
        int h = x * 0x2F0B4C47 ^ y * 0x5F356495 ^ z * 0x3C6EF372;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return (h ^ h >>> 15) & 0x7FFFFFFF;
    }
}
