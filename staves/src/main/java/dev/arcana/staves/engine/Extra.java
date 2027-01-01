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
    /** Pulls in what is near for a moment. */
    BOUNCE_PULL,
    BOUNCE_ZAP,
    BOUNCE_RAY,
    /** A pair of beams stands there for a moment. */
    BOUNCE_BEAMS,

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
    /** Is suddenly at a foe that comes near. */
    JUMP,
    /** Now and then goes out as soon as it is cast. */
    MISFIRE,

    // Once.
    /** Takes in its caster's other projectiles nearby, and their damage. */
    DEVOUR,
    /** A slower copy to either side. */
    SPLIT_OFF,
    /** Falls apart into bolts straight down once it falls. */
    RAIN,
    /** Falls apart into bolts all around once it is slow. */
    STAR,

    // Materials (they need the materials mod): it leaves one behind and covers what it hits with it.
    TRAIL_WATER,
    TRAIL_OIL,
    TRAIL_ACID,
    TRAIL_SLUDGE,
    TRAIL_POWDER,

    // Lines between it and others of its caster that have the same.
    LINE_FIRE,
    LINE_SPARKS,
    LINE_POWDER,
    LINE_SLUDGE,

    // It changes what it flies past into something else.
    WATER_TO_SLUDGE,
    BLOOD_TO_ACID,
    MOLTEN_TO_BLOOD,
    SLUDGE_TO_ACID,
    LIQUID_TO_BLASTS,
    GROUND_TO_SAND,
    /** Everything soft or liquid into one thing, another with every cast. */
    STRANGE_CHANGE,
    /** Nothing is left of it. */
    EAT_GROUND,

    THROW_RAYS,
    THROW_VINES,
    /** It lights up what is around it. */
    LIGHT,
    /** Four rays point away from it and turn. */
    ORBIT_RAYS,
    /** Stronger for every foe around where it is cast, the more health the more. */
    CROWD_POWER,
    /** Turns away a few shots of the other side that come near its front. */
    SHIELD,
    RAINBOW_TRAIL,

    // Four things that circle it as long as it flies.
    ORBIT_DISCS,
    ORBIT_FIRE,
    ORBIT_BOMBS,
    ORBIT_COPIES,

    // On a creature it hits: something that clings to it for a while, one of each kind.
    CLING_FIRE,
    CLING_ZAPS,
    CLING_VINES,
    CLING_PULL,
    /** The creature is suddenly somewhere else nearby. */
    SEND_AWAY,
    /** Kills it if it has little health left. */
    PETRIFY,
    /** A blighted creature fights for the players for a minute. */
    CHARM,
    /** What dies of it rises again to help the players. */
    RAISE,
    /** A blast if the creature is covered in ooze. */
    OOZE_BLAST,
    OOZE_BLAST_GREAT,
    /** A blast if the creature is covered in spirits. */
    SPIRIT_BLAST,
    SPIRIT_BLAST_GREAT,

    // Where it ends.
    COPIES_AT_END,
    BOMBLETS,
    /** A crackling row of tiny blasts. */
    CRACKERS,
    /** The ground around falls down. */
    CRUMBLE,
    /** Becomes some other spell. */
    SURPRISE,
    /** Goes on as a copy of itself, {@link #CHAIN_LENGTH} projectiles in all. */
    CHAIN;

    public static final int CHAIN_LENGTH = 5;

    /** Whether it happens at each bounce. */
    public boolean atBounce() {
        return ordinal() <= BOUNCE_BEAMS.ordinal();
    }
}
