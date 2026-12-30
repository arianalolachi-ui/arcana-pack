package dev.arcana.materials.sim;

/**
 * Everything a grid cell can hold, one byte each ({@link #id()}). Pure Java: the Minecraft side maps blocks to these.
 *
 * <p>All numbers are our own and are meant to be tuned by eye.
 */
public enum Material {
    AIR(Kind.EMPTY, 0, 1, 0, 0),
    /** A block of the world that nothing here can harm: glass, bedrock, containers, or a place that is not loaded. */
    WALL(Kind.SOLID, 0, 1, 0, 0),
    SAND(Kind.POWDER, 40, 1, 0, 0),
    WATER(Kind.LIQUID, 20, 2, 12, 0),
    OIL(Kind.LIQUID, 10, 2, 8, 40),
    LAVA(Kind.LIQUID, 30, 4, 3, 0),
    SMOKE(Kind.GAS, 0, 4, 0, 0),
    STEAM(Kind.GAS, 0, 4, 0, 0),
    FLAME(Kind.FIRE, 0, 2, 0, 0),
    /** What molten rock becomes when it meets water. Solid from then on; reads back from the world as EARTH. */
    ROCK(Kind.SOLID, 0, 1, 0, 0),
    /** Any other full block of the world: acid eats it and burning powder can crack it. The simulation never makes it. */
    EARTH(Kind.SOLID, 0, 1, 0, 0),
    BLOOD(Kind.LIQUID, 21, 2, 10, 0),
    /** Poisonous. Water slowly turns it into water. */
    SLUDGE(Kind.LIQUID, 17, 2, 9, 0),
    /** Eats nearly everything it touches and slowly goes up in fumes. */
    ACID(Kind.LIQUID, 15, 2, 10, 0),
    /** Goes off cell by cell when fire reaches it. Always catches, so a thin trail of it doesn't go out. */
    GUNPOWDER(Kind.POWDER, 42, 1, 0, 100),
    /** Thick and slow. Puts out fire, and is used up doing so. */
    SLIME(Kind.LIQUID, 26, 4, 3, 0),
    /** Rises from sludge that meets molten rock. Poisonous. */
    TOXIC_GAS(Kind.GAS, 0, 4, 0, 0),
    /** What acid leaves of the things it eats. Harmless, but it burns. */
    FUMES(Kind.GAS, 0, 4, 0, 90),
    /** Molten rock cooled by sludge. Poisonous to touch. */
    TAINTED_ROCK(Kind.SOLID, 0, 1, 0, 0),
    /** What blasts and digging bolts leave of soft ground, and of stone. */
    LOOSE_EARTH(Kind.POWDER, 40, 1, 0, 0),
    RUBBLE(Kind.POWDER, 44, 1, 0, 0),
    /** Strong drink. Burns off fast, dissolves slime, goes to the head. */
    SPIRITS(Kind.LIQUID, 19, 2, 12, 60),
    /** Clings to the skin and keeps hurting. Turns blood to slime. */
    VENOM(Kind.LIQUID, 18, 2, 9, 0),
    /** Catches slowly, so fire creeps through a heap of it. */
    COAL(Kind.POWDER, 38, 1, 0, 14),
    /** Lies on water. Heat melts it, and it puts out the flame that does. */
    SNOW(Kind.POWDER, 5, 2, 0, 0);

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

    /** True for materials that move; false for air and everything solid. */
    public boolean moves() {
        return kind != Kind.EMPTY && kind != Kind.SOLID;
    }

    private static final Material[] BY_ID = values();

    public static Material byId(int id) {
        return BY_ID[id];
    }
}
