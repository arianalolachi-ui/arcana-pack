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
        RAIN
    }

    public static final Area NONE = new Area(Kind.NONE, 0.0, 1, 0.0, 0.0);

    /** Whether its shards are what it sends out as it lives, rather than what it bursts into. */
    public boolean sends() {
        return kind == Kind.EMIT || kind == Kind.BLASTS || kind == Kind.RAIN;
    }

    /** Whether it waits to be set off, rather than going off by itself when its time is up. */
    public boolean waits() {
        return kind == Kind.TRIP || kind == Kind.DORMANT;
    }
}
