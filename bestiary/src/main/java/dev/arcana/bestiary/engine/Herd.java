package dev.arcana.bestiary.engine;

/**
 * Which enemies belong together. As in Noita, nobody's shots hurt their own herd, though explosions hurt everyone; a
 * herd may be at war with another; and someone hit by an outsider hits back.
 */
public enum Herd {
    /** Shamblers. */
    DEAD,
    /** Skitterlings. */
    VERMIN,
    /** Sappers and Scattergunners: they can't stand the dead, who don't mind them. */
    RAIDERS,
    /** Cinder Adepts. */
    CASTERS,
    /** Blight and Caustic Bloats. */
    BLOATS,
    /** Gnawers: they go for anything small that flies. */
    RODENTS,
    /** Duskwings. */
    BATS,
    /** Cinderflies. */
    FLIES;

    /** A herd attacks whom it likes less than this. */
    private static final int HOSTILE = 25;
    /** What one step of a changed mood adds or takes. */
    private static final int MOOD_STEP = 25;

    /** How well this herd gets on with another: 0 = hates it, 100 = its own. It needn't be mutual. */
    int feeling(Herd other) {
        if (this == other) {
            return 100;
        }
        boolean hunts = switch (this) {
            case RAIDERS -> other == DEAD || other == RODENTS;
            case RODENTS -> other == BATS || other == FLIES;
            default -> false;
        };
        if (hunts) {
            return 10;
        }
        if (other == RAIDERS && (this == DEAD || this == RODENTS)) {
            return 40; // they know who hunts them
        }
        return this == VERMIN || other == VERMIN ? 60 : 80;
    }

    /** Whether one of this herd attacks one of the other on sight. Every herd attacks players. */
    public boolean attacks(Herd other) {
        return attacks(other, 0);
    }

    /** @param mood 0 as usual, less = more hatred, more = more love. Nobody ever attacks their own herd */
    public boolean attacks(Herd other, int mood) {
        return this != other && feeling(other) + MOOD_STEP * mood < HOSTILE;
    }
}
