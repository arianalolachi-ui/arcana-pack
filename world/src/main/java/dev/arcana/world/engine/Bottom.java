package dev.arcana.world.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * What lies below the last rest room; the same in every run, but for the shape of the rock around it. Its shaft comes out
 * over a bridge that crosses a sea of lava and climbs to a roofed platform: there the boss hangs, with what everyone came
 * for beneath it. Under the lava, reached only through the portal the boss leaves, is the chamber where a run is won.
 */
public final class Bottom {

    private static final int ARENA_HEIGHT = 64;
    private static final int VAULT_HEIGHT = 32;
    /** First y above it all. */
    public static final int TOP = Descent.restBottom(Descent.LAYERS - 1);
    /** First y above the chamber's part. */
    public static final int VAULT_TOP = TOP - ARENA_HEIGHT;
    public static final int BOTTOM = VAULT_TOP - VAULT_HEIGHT;

    /** The middle of the platform. */
    public static final int MID_X = 62;
    public static final int MID_Z = Descent.DEPTH / 2;
    /** First free y on the platform, and on the low end of the bridge. */
    public static final int DECK = TOP - 36;
    public static final int LOW = DECK - 5;
    /** Where the boss hangs. */
    public static final int HOME_Y = DECK + 7;
    /** First free y above the lava. */
    public static final int LAVA_TOP = DECK - 14;
    /** Where what everyone came for turns up again when its bearer is lost, once the portal may be in the middle. */
    public static final int BACK_X = MID_X + 6;

    private static final int HALF_X = 22;
    private static final int HALF_Z = 11;
    private static final int BRIDGE_X0 = MID_X + HALF_X;
    private static final int BRIDGE_X1 = 144;
    private static final int BRIDGE_HALF = 4;
    private static final int ARCH = 11;
    private static final int HEADROOM = 6;

    /** The chamber: the first free y at its ends; the ground rises to the machine in its middle. */
    public static final int VAULT_FLOOR = BOTTOM + 6;
    public static final int MACHINE_X = 80;
    public static final int MACHINE_Y = VAULT_FLOOR + 6;
    public static final int VAULT_ARRIVE_X = 46;
    /** Where the reward lies, on the way to the machine. */
    public static final int REWARD_X = 54;
    private static final int VAULT_HALF_X = 38;
    private static final int VAULT_HALF_Z = 16;
    private static final int WALL = 3;

    private final long seed;

    Bottom(long seed) {
        this.seed = seed;
    }

    public static boolean inArena(double y) {
        return y < TOP && y >= VAULT_TOP;
    }

    public static boolean inVault(double y) {
        return y < VAULT_TOP && y >= BOTTOM;
    }

    /** First free y on the bridge or the platform. */
    static int deck(int x) {
        return x <= BRIDGE_X0 ? DECK : DECK - Math.min(DECK - LOW, (x - BRIDGE_X0 + 3) / 4);
    }

    private static int roof(int dx) {
        return DECK + 20 - dx / 4;
    }

    /**
     * What comes loose when it is taken: two holes in the roof, through which the lava above runs down, and a piece of the
     * bridge.
     */
    public static List<int[]> loose() {
        List<int[]> out = new ArrayList<>();
        holes(out, 0, 2);
        for (int x = BRIDGE_X0 + 4; x < BRIDGE_X0 + 8; x++) {
            for (int dz = -BRIDGE_HALF; dz <= BRIDGE_HALF; dz++) {
                for (int y = deck(x) - 8; y <= deck(x) + 1; y++) {
                    Mat mat = built(x, y, MID_Z + dz);
                    if (mat != null && mat != Mat.AIR) {
                        out.add(new int[]{x, y, MID_Z + dz});
                    }
                }
            }
        }
        return out;
    }

    /** Where the lava comes down through the holes. */
    public static List<int[]> falls() {
        List<int[]> out = new ArrayList<>();
        holes(out, DECK - roof(14), 2);
        return out;
    }

    /** The blocks of both holes, from and to counted from the roof's lower side. */
    private static void holes(List<int[]> out, int from, int to) {
        for (int side : new int[]{-1, 1}) {
            for (int dx = 14; dx <= 15; dx++) {
                for (int dz = 8; dz <= 9; dz++) {
                    for (int y = roof(dx) + from; y < roof(dx) + to; y++) {
                        out.add(new int[]{MID_X + side * dx, y, MID_Z - side * dz});
                    }
                }
            }
        }
    }

    /** The rock of one column of the arena: open from {@code floor} up to below {@code ceiling}. */
    record Cave(double floor, double ceiling) {
    }

    Cave cave(int x, int z) {
        double edge = Math.min(Math.min(x - 9, 147 - x), Math.min(z - 6, Descent.DEPTH - 6 - z))
                + 2.5 * Noise.at(seed + 71, x / 7.0, 0.5, z / 7.0);
        if (edge <= 0) {
            return new Cave(TOP, TOP);
        }
        double near = Math.max(0, 1 - Math.abs(x - MID_X) / 60.0);
        double rim = Math.max(0, 6 - edge);
        double ceiling = DECK + 11 + 15 * near + 4 * Noise.at(seed + 72, x / 6.0, 0.5, z / 6.0) - 2 * rim;
        double floor = VAULT_TOP + 7 + 2.5 * Noise.at(seed + 73, x / 8.0, 0.5, z / 8.0) + rim;
        return new Cave(floor, Math.min(ceiling, TOP - 5));
    }

    Mat at(int x, int y, int z, Cave cave) {
        if (y < VAULT_TOP) {
            return vault(x, y, z);
        }
        boolean shaft = x >= RestRoom.SHAFT_X0 && x < RestRoom.SHAFT_X1 && z >= RestRoom.WAY_Z0 && z < RestRoom.WAY_Z1;
        if (shaft && y >= LOW) {
            return Mat.AIR;
        }
        // Nobody digs from here back up into the rest room, or down into the chamber.
        if (y >= TOP - 4 || y < VAULT_TOP + 4) {
            return Mat.DENSE;
        }
        Mat built = built(x, y, z);
        if (built != null) {
            return built;
        }
        if (y < cave.floor || y >= cave.ceiling) {
            return Mat.KILN_ROCK;
        }
        return y < LAVA_TOP ? Mat.LAVA : Mat.AIR;
    }

    /** The platform, its roof and the bridge, or null where there is only the cave. */
    private static Mat built(int x, int y, int z) {
        int dx = Math.abs(x - MID_X);
        int dz = Math.abs(z - MID_Z);
        if (dx <= HALF_X + 2 && dz <= HALF_Z + 4 && y >= DECK) {
            int roof = roof(dx);
            if (y > roof + 1) {
                return dx <= HALF_X - 3 && dz <= HALF_Z + 1 && y <= DECK + 23 ? Mat.LAVA : Mat.KILN_ROCK;
            }
            if (y >= roof) {
                return Mat.KILN_STONE;
            }
            if ((dx == 8 || dx == 9 || dx == 19 || dx == 20) && (dz == 9 || dz == 10)) {
                return y == DECK + 3 && dz == 9 ? Mat.HALL_LAMP : Mat.KILN_STONE;
            }
            return dx == 0 && dz == 0 && y == DECK ? Mat.PEDESTAL : Mat.AIR;
        }
        if (dx <= HALF_X && dz <= HALF_Z) {
            if (y >= DECK - 2) {
                return y == DECK - 1 && (dx == HALF_X || dz == HALF_Z || dx == dz && dx <= 4) ? Mat.HALL_GILT : Mat.KILN_STONE;
            }
            return dz >= 7 && dz <= 9 && arch(dx, DECK - y) ? Mat.KILN_STONE : null;
        }
        if (x <= BRIDGE_X0 || x > BRIDGE_X1 || dz > BRIDGE_HALF) {
            return null;
        }
        int deck = deck(x);
        int along = x - BRIDGE_X0;
        if (y >= deck) {
            if (dz == BRIDGE_HALF && along % 6 == 0) {
                return y == deck ? Mat.KILN_STONE : y == deck + 1 && along % 12 == 0 ? Mat.HALL_LAMP : null;
            }
            return y < deck + HEADROOM ? Mat.AIR : null;
        }
        if (y >= deck - 2) {
            return Mat.KILN_STONE;
        }
        return dz >= 1 && dz <= 3 && arch(along, deck - y) ? Mat.KILN_STONE : null;
    }

    /** Piers that go down into the lava, with an arch between each two. */
    private static boolean arch(int along, int below) {
        int pier = Math.min(along % ARCH, ARCH - along % ARCH);
        return pier == 0 || below - 2 <= 5 - pier;
    }

    private static Mat vault(int x, int y, int z) {
        int dx = Math.abs(x - MACHINE_X);
        int dz = Math.abs(z - MID_Z);
        int ceiling = VAULT_FLOOR + 18 - dz * dz / 40;
        int floor = vaultFloor(x, z);
        if (dx <= VAULT_HALF_X && dz <= VAULT_HALF_Z && y >= floor && y < ceiling) {
            if (dx <= 1 && dz <= 1 && y < MACHINE_Y) {
                return Mat.HALL_GILT;
            }
            if (dx == 0 && dz == 0 && y < MACHINE_Y + 2) {
                return Mat.ATHANOR;
            }
            if (dx == 4 && dz == 4 && y < MACHINE_Y + 4) {
                return y == MACHINE_Y + 3 ? Mat.HALL_LAMP : Mat.HALL_GILT;
            }
            if (y == ceiling - 1 && dz == 7 && dx % 12 == 6) {
                return Mat.HALL_LAMP;
            }
            // Ribs along both walls, with a lamp between each two.
            if (dz == VAULT_HALF_Z) {
                return dx % 12 == 0 ? Mat.HALL_GILT : dx % 6 == 3 && y == VAULT_FLOOR + 4 ? Mat.HALL_LAMP : Mat.AIR;
            }
            return Mat.AIR;
        }
        boolean shell = dx <= VAULT_HALF_X + WALL && dz <= VAULT_HALF_Z + WALL && y >= VAULT_FLOOR - WALL && y < ceiling + WALL;
        return shell ? Mat.KILN_STONE : Mat.DENSE;
    }

    /** First free y in the chamber, next to the machine. */
    public static int vaultFloor(int x, int z) {
        double r = Math.hypot((x - MACHINE_X) / 24.0, (z - MID_Z) / 14.0);
        return VAULT_FLOOR + Math.min(5, (int) (6.5 * Math.max(0, 1 - r)));
    }
}
