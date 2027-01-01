package dev.arcana.staves.engine;

/**
 * What a bolt keeps doing to everything around it while it lives, whether it flies or stays where it was cast.
 *
 * @param radius how far it reaches, in blocks
 * @param every  ticks between two turns
 * @param power  strength, in the unit of its kind
 * @param eats   radius in blocks of the soft ground it cuts away on its path (0 = none)
 */
public record Area(Kind kind, double radius, int every, double power, double eats) {

    public enum Kind {
        NONE,
        /** Goes off when a creature comes near once it has lain there a while, or when a blast reaches it. */
        TRIP,
        /** Goes off only when a blast reaches it or its caster sets it off. */
        DORMANT,
        /** Draws everything toward it, bolts too, by up to {@code power} blocks a tick each turn. */
        PULL,
        /** The same, away from it. */
        PUSH,
        /** Sends out its {@link Shards} each turn, {@code power} degrees further round than the turn before. */
        EMIT,
        /** Chills foes for {@code power} ticks. */
        FREEZE,
        /** Heals everyone by {@code power}. */
        HEAL,
        /** Hurts everyone by {@code power}, its caster too. */
        SHOCK,
        /** Lifts everyone, at {@code power} blocks a tick faster each turn. */
        LIFT,
        /** Throws everyone to a random free place up to {@code power} blocks away. */
        WARP,
        /** Puts everything loose or alive, bolts too, in its middle. */
        GATHER,
        /** Its {@link Shards} go off at random places within its radius, now and then right at a foe. */
        BLASTS,
        /** Its {@link Shards} fall from up to {@code power} blocks above it, or from the ceiling. */
        RAIN,
        /** Every other bolt within its radius becomes the one its {@link Shards} name, whoever cast it. */
        TURN,
        /** A level sheet, {@code radius} blocks to each side, that hurts whoever touches it by {@code power}. */
        FLOOR,
        /** The same, upright and across the way it was cast. */
        WALL,
        /** The same, as the six sides of a cube. */
        CAGE,
        /** Leaves its {@link Shards} standing around it as it flies, and touches nobody itself. */
        TRAIL,
        /** Stops shots that come in from outside, until they have cost it {@code power} points of damage. */
        SHIELD,
        /** {@code power} small shields that circle its caster, {@code radius} blocks away ({@link Guard}). */
        RING,
        /** Its {@link Shards} strike out from it, mostly at whoever is within its radius. */
        LASH,
        /** Turns every shot in it into its {@link Shards}, sent outward. */
        STRIKE,
        /** Whoever is in it hits harder for {@code power} ticks. */
        RAGE,
        /** Every foe in it is a sheep for {@code power} ticks. */
        SHEEP,
        /** Every foe in it is something else, nobody knows what, for {@code power} ticks. */
        CHANGE,
        /** Every shot in it, whoever's, becomes a harmless animal. */
        ANIMALS,
        /** Opens a pit around itself, and great worms come down from up to {@code power} blocks above it. */
        WORMS,
        /** Draws shots alone toward its middle, by up to {@code power} blocks a tick each turn. */
        BEND
    }

    /** Half as thick as a barrier is, in blocks. */
    private static final double SKIN = 0.15;

    public static final Area NONE = new Area(Kind.NONE, 0.0, 1, 0.0, 0.0);

    /** Whether its shards are what it sends out as it lives, rather than what it bursts into. */
    public boolean sends() {
        return kind == Kind.EMIT || kind == Kind.BLASTS || kind == Kind.RAIN || kind == Kind.TRAIL
                || kind == Kind.STRIKE || kind == Kind.TURN || kind == Kind.LASH;
    }

    public boolean barrier() {
        return kind == Kind.FLOOR || kind == Kind.WALL || kind == Kind.CAGE;
    }

    /**
     * Whether an upright box touches this barrier.
     *
     * @param x  the box's middle as seen from the barrier's, and y and z
     * @param hx half the box's size, and hy and hz
     * @param nx the level direction a WALL faces, length 1, and nz
     */
    public boolean touches(double x, double y, double z, double hx, double hy, double hz, double nx, double nz) {
        return switch (kind) {
            case FLOOR -> Math.abs(x) <= radius + hx && Math.abs(z) <= radius + hz && Math.abs(y) <= SKIN + hy;
            case WALL -> Math.abs(x * nx + z * nz) <= SKIN + hx * Math.abs(nx) + hz * Math.abs(nz)
                    && Math.abs(z * nx - x * nz) <= radius + hx * Math.abs(nz) + hz * Math.abs(nx)
                    && Math.abs(y) <= radius + hy;
            case CAGE -> {
                double out = radius + SKIN;
                double in = radius - SKIN;
                boolean reaches = Math.abs(x) <= out + hx && Math.abs(y) <= out + hy && Math.abs(z) <= out + hz;
                boolean within = Math.abs(x) + hx < in && Math.abs(y) + hy < in && Math.abs(z) + hz < in;
                yield reaches && !within;
            }
            default -> false;
        };
    }

    /** Whether it waits to be set off, rather than going off by itself when its time is up. */
    public boolean waits() {
        return kind == Kind.TRIP || kind == Kind.DORMANT;
    }
}
