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
    /** Sappers, Scattergunners and Squibs: they can't stand the dead, who don't mind them. */
    RAIDERS,
    /** Cinder Adepts. */
    CASTERS,
    /** Blight, Caustic and Brood Bloats. */
    BLOATS,
    /** Gnawers: they go for bats, insects and flames. */
    RODENTS,
    /** Duskwings and Gloamwings. */
    BATS,
    /** Cinderflies and Kilnwasps. */
    FLIES,
    /** Scorchskulls. They and the Gnawers can't stand each other. */
    FLAMES,
    /** Whoever fights for the players (the perks mod calls them). Every other herd is their enemy, whatever its mood. */
    FRIENDS;

    /** A herd attacks whom it likes less than this. */
    private static final int HOSTILE = 25;
    /** What one step of a changed mood adds or takes. */
    private static final int MOOD_STEP = 25;

    /** How well this herd gets on with another: 0 = hates it, 100 = its own. It needn't be mutual. */
    int feeling(Herd other) {
        if (this == other) {
            return 100;
        }
        if (this == RAIDERS && (other == DEAD || other == RODENTS)) {
            return 10;
        }
        if (this == RODENTS && (other == BATS || other == FLIES || other == FLAMES) || this == FLAMES && other == RODENTS) {
            return 10;
        }
        if (this == DEAD && other == RAIDERS) {
            return 40;
        }
        return this == VERMIN || other == VERMIN ? 60 : 80;
    }

    /** Whether one of this herd attacks one of the other on sight. Every herd but the friends attacks players. */
    public boolean attacks(Herd other) {
        return attacks(other, 0);
    }

    /** @param mood 0 as usual, less = more hatred, more = more love. Nobody ever attacks their own herd */
    public boolean attacks(Herd other, int mood) {
        if (this == FRIENDS || other == FRIENDS) {
            return this != other;
        }
        return this != other && feeling(other) + MOOD_STEP * mood < HOSTILE;
    }
}
