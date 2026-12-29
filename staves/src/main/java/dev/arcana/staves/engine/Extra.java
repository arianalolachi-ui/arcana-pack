package dev.arcana.staves.engine;

/**
 * Something a modifier makes a projectile do besides flying and hitting: at each bounce, on its way, or where it ends.
 * What comes out carries none of the shot's modifiers and no trigger, so nothing here feeds itself without end.
 */
public enum Extra {
    // At each bounce. A projectile has one of these: the last one added.
    BOUNCE_BLAST,
    BOUNCE_POP,
    BOUNCE_BUBBLES,
    /** Four copies of itself, crosswise. */
    BOUNCE_COPIES,
    BOUNCE_ZAP,

    // Again and again on its way.
    THROW_FIRE,
    THROW_ZAPS,
    /** To both sides of its path. */
    THROW_FIRE_SIDEWAYS,
    /** Copies of itself in any direction. */
    COPIES_ANYWHERE,
    COPIES_DOWN,
    COPIES_UP,
    /** Copies that stay about where they were made. */
    COPIES_BEHIND,
    /** Hurts everything close to its path. */
    STING,

    // Once.
    /** Takes in its caster's other projectiles nearby, and their damage. */
    DEVOUR,
    /** A slower copy to either side. */
    SPLIT_OFF,
    /** Falls apart into bolts straight down once it falls. */
    RAIN,
    /** Falls apart into bolts all around once it is slow. */
    STAR,

    // Where it ends.
    COPIES_AT_END,
    BOMBLETS,
    /** Goes on as a copy of itself, {@link #CHAIN_LENGTH} projectiles in all. */
    CHAIN;

    public static final int CHAIN_LENGTH = 5;

    /** Whether it happens at each bounce. */
    public boolean atBounce() {
        return ordinal() <= BOUNCE_ZAP.ordinal();
    }
}
