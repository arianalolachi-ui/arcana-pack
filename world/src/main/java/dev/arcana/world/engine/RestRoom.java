package dev.arcana.world.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * The rest room below a layer; the same in every run, and laid out as Noita's (docs/DESIGN.md sections 7 and 9), ten of its
 * pixels to a block. From left to right: the ruined end where you arrive, two pools with the healing on a pedestal between
 * them, the shop, a slope down to the domed room with the perk altar, and a narrow way up to a ledge. From there you drop
 * down a shaft into the next layer, or to what lies below the last. Heights in here count from the bottom of its part of the stack.
 */
public record RestRoom(int layer) {

    public static final int X0 = 29;
    public static final int Z0 = 21;
    public static final int Z1 = 43;
    public static final int MID_Z = 32;

    /** The way out: up from {@code WAY_X0} to the ledge on top of the wall, which is what closes behind you, then down. */
    public static final int WAY_X0 = 122;
    public static final int LEDGE_X0 = 125;
    public static final int SHAFT_X0 = 128;
    public static final int SHAFT_X1 = 134;
    public static final int WAY_Z0 = 29;
    public static final int WAY_Z1 = 35;

    /** In the dip of the ruined end. */
    public static final int ARRIVE_X = 43;
    /** On the pedestal, the stone that brings the dead back in the middle, where Noita puts a second player back. */
    public static final int HEART_X = 61;
    public static final int WAKE_X = 63;
    public static final int WAKE_Z = MID_Z;
    public static final int REFRESH_X = 65;
    public static final int ALTAR_X = 110;
    /** On the right one of the two ledges above the altar. */
    public static final int REROLL_X = 118;
    /** The crystal that keeps worms out, in its closed chamber below the shop. */
    public static final int CRYSTAL_X = 80;
    /** The statue at the entrance. The other one is at the foot of the way out, at {@link #LEDGE_X0}. */
    public static final int STATUE_X = 35;
    public static final int STATUE_Z = 28;

    /** Where things stand, as the first free height: the floor, the pedestal, the shop, the altar's room, its ledges, the way out. */
    private static final int FLOOR = 17;
    private static final int PEDESTAL = FLOOR + 2;
    private static final int SHOP = FLOOR - 1;
    private static final int LOW = FLOOR - 4;
    private static final int SHELF = LOW + 5;
    private static final int LEDGE = 22;
    private static final int LEDGE_TOP = 25;
    private static final int POOL_BOTTOM = 8;
    private static final int CHAMBER = 8;
    private static final int CHAMBER_TOP = 13;
    private static final int TOP = 28;
    /** Nobody digs down from here past the shaft: below that the room hangs in the world's own rock. */
    private static final int SEALED = 3;

    private static final int WATCH_X0 = 27;
    private static final int WATCH_X1 = LEDGE_X0 + 1;
    private static final int WATCH_Z0 = Z0 - 3;
    private static final int WATCH_Z1 = Z1 + 2;
    private static final int WATCH_LOW = POOL_BOTTOM - 2;
    private static final int WATCH_HIGH = TOP + 2;

    private static final int POOL1 = 54;
    private static final int PEDESTAL_X0 = 60;
    private static final int POOL2 = 66;
    private static final int POOLS_END = 72;
    private static final int PEDESTAL_Z0 = 28;
    private static final int PEDESTAL_Z1 = 37;
    private static final int SHOP_X0 = 75;
    private static final int SHOP_X1 = 91;
    private static final int SLOPE_X0 = 95;
    private static final int DOME_X0 = 102;
    private static final int DOME_X1 = 120;
    private static final int CHAMBER_X0 = 78;
    private static final int CHAMBER_X1 = 83;

    /** x of the goods: Noita's row is as wide for more of them, so they stand closer together then. */
    public static int shopX(int column, int columns) {
        return columns <= Stock.COLUMNS ? SHOP_X0 + 2 + 3 * column : column < 8 ? SHOP_X0 + 1 + 2 * column : SHOP_X0 + 2 + 4 * (column - 8);
    }

    /** z of the goods: the first row stands along the wall, the second hangs on the wall above it. */
    public static int shopZ(int row) {
        return Z0 + 1 - row;
    }

    /** First free y above a pedestal of the first row or a shelf of the second. */
    public int shopY(int row) {
        return bottom() + SHOP + (row == 0 ? 1 : 3);
    }

    private int bottom() {
        return Descent.restBottom(layer);
    }

    /** First free y above the hall's floor. */
    public int floor() {
        return bottom() + FLOOR;
    }

    /** Where whoever arrives stands: in the dip. */
    public int arriveY() {
        return floor() - 2;
    }

    public int pedestalY() {
        return bottom() + PEDESTAL;
    }

    public int shopFloor() {
        return bottom() + SHOP;
    }

    /** The altar's block stands on two low steps. */
    public int altarY() {
        return bottom() + LOW + 2;
    }

    public int altarFloor() {
        return bottom() + LOW;
    }

    public int rerollY() {
        return bottom() + SHELF;
    }

    public int crystalY() {
        return bottom() + CHAMBER + 1;
    }

    /** First free y on the ledge from which the shaft goes down. */
    public int ledgeY() {
        return bottom() + LEDGE;
    }

    /** What falls shut: the opening above the ledge. {@code [x0, y0, z0, x1, y1, z1]}, the last three not included. */
    public int[] gate() {
        return new int[]{LEDGE_X0, bottom() + LEDGE, WAY_Z0, SHAFT_X0, bottom() + LEDGE_TOP, WAY_Z1};
    }

    /** Lowest and highest of what is open in here, the shaft aside. */
    public int lowest() {
        return bottom() + POOL_BOTTOM;
    }

    public int highest() {
        return bottom() + TOP;
    }

    /** True once someone this deep has left: the room's own floors, pools and chamber are all higher. */
    public int leftBelow() {
        return bottom() + POOL_BOTTOM - 2;
    }

    /** Anywhere in the room up to the ledge, but not in the shaft. */
    public boolean inHall(double x, double y, double z) {
        return x >= X0 && x < SHAFT_X0 && z >= Z0 && z < Z1 && y >= lowest() && y < highest();
    }

    /**
     * The bricks the gods watch, as in Noita: a shell one block thick deep in the walls, above, below, at the left end and
     * in the wall under the ledge. The way out is not watched. Noita has only lines there; the walls in front and behind are ours.
     */
    public List<int[]> watched() {
        List<int[]> all = new ArrayList<>();
        for (int x = WATCH_X0; x <= WATCH_X1; x++) {
            for (int z = WATCH_Z0; z <= WATCH_Z1; z++) {
                for (int h = WATCH_LOW; h <= WATCH_HIGH; h++) {
                    boolean shell = x == WATCH_X0 || z == WATCH_Z0 || z == WATCH_Z1 || h == WATCH_LOW || h == WATCH_HIGH
                            || x == WAY_X0 - 1 && h >= LEDGE + 2;
                    boolean way = h >= LEDGE - 1 && between(z, WAY_Z0 - 2, WAY_Z1 + 2);
                    if (shell || x == WATCH_X1 && !way) {
                        all.add(new int[]{x, bottom() + h, z});
                    }
                }
            }
        }
        return all;
    }

    /** First free height of the floor, for every x up to the wall with the ledge. */
    private static int floorAt(int x) {
        if (x < 32) {
            return x < 31 ? FLOOR + 2 : FLOOR + 1;
        }
        if (x >= 37 && x < 49) {
            return x < 39 || x >= 47 ? FLOOR - 1 : FLOOR - 2;
        }
        if (x >= SHOP_X0 && x < SHOP_X1) {
            return SHOP;
        }
        return x < SLOPE_X0 ? FLOOR : Math.max(LOW, FLOOR - 1 - (x - SLOPE_X0));
    }

    /** First height that is closed again, in the middle of the room. */
    private static int ceilingAt(int x) {
        if (x < SHOP_X0 - 1) {
            return x < 31 ? 22 : x < 33 ? 24 : x < 38 ? 25 : x < 41 ? 23 : x < 44 ? 25 : x < 47 ? 24 : x < 52 ? 25
                    : x < 58 || x >= 68 ? 26 : 25;
        }
        if (x < SHOP_X1 + 1) {
            return TOP;
        }
        return x < SLOPE_X0 ? 23 : Math.max(LOW + 4, 22 - (x - SLOPE_X0));
    }

    /** The dome over the altar, lower to all sides and with a boss in its middle. */
    private static int domeAt(int x, int z) {
        double dx = (x + 0.5 - (DOME_X0 + DOME_X1) / 2.0) / 9.0;
        double dz = (z + 0.5 - (Z0 + Z1) / 2.0) / 11.0;
        double r = dx * dx + dz * dz;
        return r < 0.07 ? 24 : r < 0.45 ? 26 : r < 0.8 ? 25 : r < 1.2 ? 24 : 22;
    }

    private static boolean between(int v, int from, int to) {
        return v >= from && v < to;
    }

    /** Which blocks are open, water, plants and all. {@code h} counts from the bottom. */
    private static boolean open(int x, int h, int z) {
        boolean way = between(z, WAY_Z0, WAY_Z1);
        if (between(x, SHAFT_X0, SHAFT_X1) && way) {
            return h < (x == SHAFT_X0 || x == SHAFT_X1 - 1 ? 25 : 26);
        }
        // The shaft widens where it comes out.
        if (h < SEALED) {
            int wider = SEALED - h;
            return between(x, SHAFT_X0 - wider, SHAFT_X1 + wider) && between(z, WAY_Z0 - wider, WAY_Z1 + wider);
        }
        if (between(x, CHAMBER_X0, CHAMBER_X1) && between(z, MID_Z - 2, MID_Z + 3) && between(h, CHAMBER, CHAMBER_TOP)) {
            return true;
        }
        if (x < X0 || x >= SHAFT_X0) {
            return false;
        }
        if (way && x >= WAY_X0 && (between(h, LEDGE, LEDGE_TOP) || x < LEDGE_X0 && between(h, LOW, LEDGE_TOP))) {
            return true;
        }
        if (x < SLOPE_X0) {
            boolean pool = between(x, POOL1, PEDESTAL_X0) || between(x, POOL2, POOLS_END);
            if (pool && between(h, POOL_BOTTOM, FLOOR) && between(z, Z0, Z1)) {
                return true;
            }
            // The ruined end is narrower and uneven.
            int in = x < 31 ? 6 : x < 33 ? 4 : x < 50 ? (int) (Rand.mix(x / 2, 5) >>> 62) + (x < 38 ? 2 : 0) : 0;
            int lower = between(z, Z0 + in + 2, Z1 - in - 2) ? 0 : 1;
            return between(z, Z0 + in, Z1 - in) && between(h, floorAt(x), ceilingAt(x) - lower);
        }
        if (x < DOME_X0) {
            return between(z, MID_Z - 6, MID_Z + 7) && between(h, floorAt(x), ceilingAt(x));
        }
        if (between(x, DOME_X0, DOME_X1) && between(z, Z0, Z1) && h < domeAt(x, z)) {
            // Below the ledges it is as wide again.
            boolean ledge = x < DOME_X0 + 3 || x >= DOME_X1 - 3;
            return h >= (ledge ? SHELF : LOW) || between(h, LOW, SHELF - 1) && between(z, Z0 + 3, Z1 - 3);
        }
        return x < LEDGE_X0 + 1 && between(z, WAY_Z0 - 2, WAY_Z1 + 2) && between(h, LOW, LOW + 4);
    }

    /** What stands or hangs in the open, or null for nothing. */
    private static Mat inside(int x, int h, int z) {
        boolean pool = between(x, POOL1, PEDESTAL_X0) || between(x, POOL2, POOLS_END);
        if (pool && h < FLOOR) {
            int silt = POOL_BOTTOM + 1 + (int) (Rand.mix(x * 31L + z, 3) >>> 63);
            return h < silt ? Mat.SILT : h == silt && Math.floorMod(Rand.mix(x * 31L + z, 4), 23) == 0 ? Mat.LOOSE_BRICK : Mat.WATER;
        }
        if (between(x, PEDESTAL_X0, POOL2) && between(z, PEDESTAL_Z0, PEDESTAL_Z1) && h < PEDESTAL) {
            return h == PEDESTAL - 1 ? Mat.GOLD_GLYPH : Mat.BRICK;
        }
        if (x == WAKE_X && z == WAKE_Z && h == PEDESTAL) {
            return Mat.WAKING_STONE;
        }
        if (between(x, ALTAR_X - 5, ALTAR_X + 6) && between(z, MID_Z - 6, MID_Z + 7) && h == LOW) {
            return Mat.TILE;
        }
        if (between(x, ALTAR_X - 3, ALTAR_X + 4) && between(z, MID_Z - 4, MID_Z + 5) && h == LOW + 1) {
            return Mat.GREEN_GLYPH;
        }
        if (x == CRYSTAL_X && z == MID_Z && h < CHAMBER_TOP) {
            return h == CHAMBER ? Mat.CRYSTAL_STAND : h == CHAMBER + 1 ? Mat.WORM_CRYSTAL : null;
        }
        if (x == STATUE_X && z == STATUE_Z && between(h, FLOOR, FLOOR + 3)) {
            return h == FLOOR ? Mat.STAFF_STATUE_LOW : h == FLOOR + 1 ? Mat.STAFF_STATUE_MIDDLE : Mat.STAFF_STATUE_TOP;
        }
        if (x == LEDGE_X0 && z == MID_Z && between(h, LOW, LOW + 3)) {
            return h == LOW ? Mat.GLOBE_STATUE_LOW : h == LOW + 1 ? Mat.GLOBE_STATUE_MIDDLE : Mat.GLOBE_STATUE_TOP;
        }
        if (between(x, 34, 36) && z == MID_Z + 5 && h == FLOOR) {
            return Mat.LOOSE_BRICK;
        }
        for (int[] lamp : LAMPS) {
            if (lamp[0] == x && lamp[2] == z && h >= lamp[1]) {
                return h == lamp[1] ? Mat.REST_LAMP : Mat.CHAIN;
            }
        }
        for (int[] vine : VINES) {
            if (vine[0] == x && vine[1] == z && h >= ceilingAt(x) - vine[2] && h < ceilingAt(x)) {
                return Mat.VINE;
            }
        }
        return null;
    }

    /** They hang from the ceiling on chains: x, height, z. */
    private static final List<int[]> LAMPS = List.of(new int[]{36, 22, MID_Z + 2},
            new int[]{57, 23, MID_Z - 6}, new int[]{57, 23, MID_Z + 6}, new int[]{69, 23, MID_Z - 6}, new int[]{69, 23, MID_Z + 6},
            new int[]{76, 23, MID_Z + 5}, new int[]{80, 23, MID_Z - 5}, new int[]{84, 23, MID_Z + 5}, new int[]{88, 23, MID_Z - 5},
            new int[]{105, 21, MID_Z - 6}, new int[]{105, 21, MID_Z + 6}, new int[]{108, 21, MID_Z - 3}, new int[]{108, 21, MID_Z + 3},
            new int[]{113, 21, MID_Z - 3}, new int[]{113, 21, MID_Z + 3}, new int[]{116, 21, MID_Z - 6}, new int[]{116, 21, MID_Z + 6},
            new int[]{131, 24, MID_Z - 2});
    /** From the ceiling of the ruined end: x, z, how long. */
    private static final List<int[]> VINES = List.of(new int[]{33, 30, 2}, new int[]{35, 34, 4}, new int[]{37, 28, 3},
            new int[]{40, 33, 2}, new int[]{42, 27, 4}, new int[]{45, 36, 5}, new int[]{46, 29, 3}, new int[]{49, 31, 2}, new int[]{51, 35, 3});

    /** What is here, for a y inside the rest room's part of the stack. */
    Mat at(int x, int y, int z) {
        int h = y - bottom();
        if (open(x, h, z)) {
            Mat in = inside(x, h, z);
            return in != null ? in : Mat.AIR;
        }
        if (h < SEALED) {
            return Mat.DENSE;
        }
        // Lamps in the low ceilings, where none can hang.
        boolean below = open(x, h - 1, z);
        if (below && z == MID_Z && (x == 99 || x == 103 || x == 117 || x == 123 || x == 126)
                || below && z == MID_Z && h == CHAMBER_TOP && (x == CRYSTAL_X - 1 || x == CRYSTAL_X + 1)) {
            return Mat.REST_LAMP;
        }
        // The way from the second pool to the chamber is filled up.
        if (between(x, POOLS_END, CHAMBER_X0) && between(z, MID_Z - 2, MID_Z + 3) && between(h, CHAMBER + 1, CHAMBER_TOP)) {
            return Mat.LOOSE_BRICK;
        }
        return h >= LOW - 1 && open(x, h + 1, z) ? Mat.TILE : Mat.BRICK;
    }
}
