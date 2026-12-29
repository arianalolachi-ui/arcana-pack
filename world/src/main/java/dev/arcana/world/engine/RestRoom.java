package dev.arcana.world.engine;

/**
 * The rest room below a layer; the same in every run. You arrive by portal at the left end, pass the healing, the shop
 * and the perk altar, and leave at the right end through a corridor and a shaft into the next layer.
 */
public record RestRoom(int layer) {

    public static final int X0 = 40;
    public static final int X1 = 120;
    public static final int Z0 = 18;
    public static final int Z1 = 46;
    public static final int HALL_HEIGHT = 12;
    /** The corridor out runs from X1 to the shaft; it is what closes behind you. */
    public static final int SHAFT_X0 = 128;
    public static final int SHAFT_X1 = 134;
    public static final int WAY_Z0 = 29;
    public static final int WAY_Z1 = 35;
    public static final int WAY_HEIGHT = 5;

    public static final int MID_Z = 32;
    public static final int ARRIVE_X = 45;
    public static final int HEART_X = 55;
    public static final int REFRESH_X = 59;
    public static final int SHOP_X0 = 66;
    public static final int SHOP_X1 = 84;
    public static final int SHOP_Z = Z0 + 4;
    public static final int ALTAR_X = 97;
    public static final int REROLL_X = 104;

    private static final int WALL = 3;

    /** First free y above the hall's floor. */
    public int floor() {
        return Descent.restBottom(layer) + 10;
    }

    /** True once someone this deep in the shaft has left the room. */
    public int leftBelow() {
        return floor() - 3;
    }

    public boolean inHall(double x, double y, double z) {
        return x >= X0 && x < X1 && z >= Z0 && z < Z1 && y >= floor() - 1 && y < floor() + HALL_HEIGHT;
    }

    boolean inWay(int x, int y, int z) {
        return x >= X1 && x < SHAFT_X1 && z >= WAY_Z0 && z < WAY_Z1 && y >= floor() && y < floor() + WAY_HEIGHT;
    }

    boolean inShaft(int x, int y, int z) {
        return x >= SHAFT_X0 && x < SHAFT_X1 && z >= WAY_Z0 && z < WAY_Z1 && y < floor()
                && y >= Descent.restBottom(layer);
    }

    /** What is here, for a y inside the rest room's part of the stack. */
    Mat at(int x, int y, int z) {
        int floor = floor();
        boolean lastOne = layer == Descent.LAYERS - 1;
        if (inHall(x, y, z) && y >= floor) {
            // Two rows of pillars, a lamp on every pillar and above the middle.
            boolean pillar = x % 16 == 0 && (z == Z0 + 1 || z == Z1 - 2);
            if (pillar) {
                return y == floor + 3 ? Mat.REST_LAMP : Mat.BRICK;
            }
            return y == floor + HALL_HEIGHT - 1 && x % 16 == 8 && z == MID_Z ? Mat.REST_LAMP : Mat.AIR;
        }
        // Below the last layer that exists there is nowhere to go yet.
        if (!lastOne && (inWay(x, y, z) || inShaft(x, y, z))) {
            return Mat.AIR;
        }
        boolean nearHall = x >= X0 - WALL && x < X1 + WALL && z >= Z0 - WALL && z < Z1 + WALL
                && y >= floor - WALL && y < floor + HALL_HEIGHT + WALL;
        boolean nearWay = x >= X1 && x < SHAFT_X1 + WALL && z >= WAY_Z0 - WALL && z < WAY_Z1 + WALL
                && y < floor + WAY_HEIGHT + WALL;
        if (nearHall && y == floor - 1 && inHall(x, y, z)) {
            return Mat.TILE;
        }
        return nearHall || nearWay ? Mat.BRICK : Mat.DENSE;
    }
}
