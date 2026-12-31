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
    SNOW(Kind.POWDER, 5, 2, 0, 0),

    // Magic liquids: each does to whoever wears or drinks it what its Power says. Acid leaves them alone.
    /** Throws people about. The only one that burns. */
    BLINK(Kind.LIQUID, 27, 2, 11, 30),
    RAGE(Kind.LIQUID, 24, 2, 11, 0),
    CHARM(Kind.LIQUID, 25, 2, 9, 0),
    /** Thins out to plain water in water. */
    VEIL(Kind.LIQUID, 28, 2, 11, 0),
    MUDDLE(Kind.LIQUID, 23, 2, 11, 0),
    HASTE(Kind.LIQUID, 22, 2, 13, 0),
    LIFT(Kind.LIQUID, 23, 2, 13, 0),
    /** What the two before make together. Lighter than both, so it floats off and they meet again. */
    GALE(Kind.LIQUID, 21, 2, 13, 0),
    WARD(Kind.LIQUID, 28, 2, 9, 0),
    /** Turns water into more of itself. */
    MANA(Kind.LIQUID, 27, 2, 11, 0),
    MEND(Kind.LIQUID, 29, 2, 9, 0),
    /** Spoils most of the others. */
    WEAK(Kind.LIQUID, 23, 2, 11, 0),
    /** Metal in crumbs. */
    COPPER(Kind.POWDER, 46, 1, 0, 0),
    /** Turns every liquid that isn't clean into water. */
    PURE(Kind.POWDER, 39, 1, 0, 0),

    // What cold makes of liquids. Heat gives back what each was made of.
    ICE(Kind.SOLID, 0, 1, 0, 0),
    BLOOD_ICE(Kind.SOLID, 0, 1, 0, 0),
    /** Poisonous to touch, like what it was. */
    SLUDGE_ICE(Kind.SOLID, 0, 1, 0, 0),
    /** Still bites. */
    ACID_ICE(Kind.SOLID, 0, 1, 0, 0),
    VENOM_ICE(Kind.SOLID, 0, 1, 0, 0),
    SLIME_ICE(Kind.SOLID, 0, 1, 0, 0),
    /** The blood of things made of ice: freezes the water it touches, and boils off in the open. */
    RIME(Kind.LIQUID, 18, 2, 11, 0),
    /** What it boils off to. As cold. */
    COLD_VAPOUR(Kind.GAS, 0, 4, 0, 0),

    /** Barely runs, holds whoever steps in it, and burns to foul gas. */
    GLUE(Kind.LIQUID, 24, 4, 2, 50),
    /** Sets where it lies: at the air, in water, and against what has set already. */
    CEMENT(Kind.LIQUID, 25, 4, 2, 0),
    CONCRETE(Kind.SOLID, 0, 1, 0, 0),
    /** Worth its weight: players pick it up by touch. */
    GOLD(Kind.POWDER, 47, 1, 0, 0);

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

    /** True for the liquids with a {@link Power}. */
    public boolean isMagic() {
        return ordinal() >= BLINK.ordinal() && ordinal() <= WEAK.ordinal();
    }

    /**
     * True for what carries electricity. In Noita every metal does, and every liquid whose file doesn't say otherwise,
     * which is oil and glue. The world's own metal blocks are the Minecraft side's business.
     */
    public boolean conducts() {
        return kind == Kind.LIQUID && this != OIL && this != GLUE || this == COPPER || this == GOLD;
    }

    /**
     * What cold turns this into: AIR for a flame that goes out, or null if cold does nothing to it. Oil, strong drink and
     * the magic liquids never freeze, in Noita either.
     */
    public Material frozen() {
        return switch (this) {
            case WATER, RIME -> ICE;
            case BLOOD -> BLOOD_ICE;
            case SLUDGE -> SLUDGE_ICE;
            case ACID -> ACID_ICE;
            case VENOM -> VENOM_ICE;
            case SLIME -> SLIME_ICE;
            case LAVA -> ROCK;
            case FLAME -> AIR;
            default -> null;
        };
    }

    /** What heat melts this into, or null. */
    public Material thawed() {
        return switch (this) {
            case ICE, SNOW -> WATER;
            case BLOOD_ICE -> BLOOD;
            case SLUDGE_ICE -> SLUDGE;
            case ACID_ICE -> ACID;
            case VENOM_ICE -> VENOM;
            case SLIME_ICE -> SLIME;
            default -> null;
        };
    }

    /** True for the ices: solid until something warms them. */
    public boolean isIce() {
        return kind == Kind.SOLID && thawed() != null;
    }

    private static final Material[] BY_ID = values();

    public static Material byId(int id) {
        return BY_ID[id];
    }
}
