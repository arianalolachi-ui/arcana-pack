package dev.arcana.materials.sim;

/**
 * Everything a grid cell can hold, one byte each ({@link #id()}). Pure Java: the Minecraft side maps blocks to these.
 *
 * <p>All numbers are our own and are meant to be tuned by eye.
 */
public enum Material {
    AIR(Kind.EMPTY, 0, 1, 0, 0),
    /** Any block that is not one of our materials. Never moves, never changes. */
    WALL(Kind.SOLID, 0, 1, 0, 0),
    SAND(Kind.POWDER, 40, 1, 0, 0),
    WATER(Kind.LIQUID, 20, 2, 12, 0),
    OIL(Kind.LIQUID, 10, 2, 8, 40),
    LAVA(Kind.LIQUID, 30, 4, 3, 0),
    SMOKE(Kind.GAS, 0, 4, 0, 0),
    STEAM(Kind.GAS, 0, 4, 0, 0),
    FLAME(Kind.FIRE, 0, 2, 0, 0),
    /** What molten rock becomes when it meets water. Solid from then on; reads back from the world as WALL. */
    ROCK(Kind.SOLID, 0, 1, 0, 0);

    public enum Kind { EMPTY, SOLID, POWDER, LIQUID, GAS, FIRE }

    private final Kind kind;
    private final int density;
    private final int period;
    private final int spread;
    private final int flammability;

    Material(Kind kind, int density, int period, int spread, int flammability) {
        this.kind = kind;
        this.density = density;
        this.period = period;
        this.spread = spread;
        this.flammability = flammability;
    }

    public byte id() {
        return (byte) ordinal();
    }

    public Kind kind() {
        return kind;
    }

    /** Denser powders and liquids sink through lighter liquids. */
    public int density() {
        return density;
    }

    /** Updated once every this many steps (1, 2 or 4). */
    public int period() {
        return period;
    }

    /** How many cells sideways a liquid looks for a place to fall (at most 16). */
    public int spread() {
        return spread;
    }

    /** Percent chance that a flame touching this sets it alight, per flame update. */
    public int flammability() {
        return flammability;
    }

    /** True for the seven materials that move; false for air, walls and cooled rock. */
    public boolean moves() {
        return kind != Kind.EMPTY && kind != Kind.SOLID;
    }

    private static final Material[] BY_ID = values();

    public static Material byId(int id) {
        return BY_ID[id];
    }
}
