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
        EMIT
    }

    public static final Area NONE = new Area(Kind.NONE, 0.0, 1, 0.0, 0.0);

    /** Whether it waits to be set off, rather than going off by itself when its time is up. */
    public boolean waits() {
        return kind == Kind.TRIP || kind == Kind.DORMANT;
    }
}
