package dev.arcana.bestiary.engine;

/**
 * Which enemies belong together. As in Noita, nobody's shots hurt their own herd, though explosions hurt everyone; a
 * herd may be at war with another; and someone hit by an outsider hits back.
 */
public enum Herd {
    /** Shamblers and Pyrebearers. */
    DEAD,
    /** Skitterlings. */
    VERMIN,
    /** Sappers, Scattergunners, Squibs, Longshots, Rattlers, Lobbers, Warcallers, Treadhulks, Stokers and Brewers: they can't stand the dead, who don't mind them. */
    RAIDERS,
    /** Cinder, Storm and Frost Adepts, and Hexers. */
    CASTERS,
    /** Blight, Caustic and Brood Bloats. */
    BLOATS,
    /** Gnawers: they go for bats, insects and flames. */
    RODENTS,
    /** Duskwings and Gloamwings. */
    BATS,
    /** Cinderflies, Kilnwasps and Mireflies. */
    FLIES,
    /** Scorchskulls. They and the Gnawers can't stand each other. */
    FLAMES,
    /** Rimeskulls: at war with everything that crawls, buzzes, drips or burns. */
    FROST,
    /** Cragbacks: they get on with ice, and with hardly anyone else. */
    GIANTS,
    /** Thornbells: nobody minds a flower. */
    FLOWERS,
    /** Gravegnaws: nobody hunts what is dead twice over. */
    SPIRITS,
    /** Menders: only rats have anything against a healer. */
    MENDERS,
    /** Torchframes: machines hate ice, and it hates them. Rats they can't stand either. */
    MACHINES,
    /** Gritworms and Delveworms: to them nearly everyone is food, and nearly everyone knows. */
    WORMS,
    /** Whoever fights for the players (the perks mod calls them). Every other herd is their enemy, whatever its mood. */
    FRIENDS,
    /** Sheep and ducks: they hurt nobody, and nearly everyone eats them. */
    HELPLESS;

    /** A herd attacks whom it likes less than this. */
    private static final int HOSTILE = 25;
    /** What one step of a changed mood adds or takes. */
    private static final int MOOD_STEP = 25;

    /** How well this herd gets on with another: 0 = hates it, 100 = its own. It needn't be mutual. */
    int feeling(Herd other) {
        if (this == other) {
            return 100;
        }
        if (other == HELPLESS) {
            return switch (this) {
                case VERMIN, FLOWERS, SPIRITS, MENDERS -> 90;
                case RAIDERS -> 40;
                case DEAD -> 10;
                default -> 0;
            };
        }
        if (this == RAIDERS && (other == DEAD || other == RODENTS)) {
            return 10;
        }
        if (this == RODENTS && (other == BATS || other == FLIES || other == FLAMES) || this == FLAMES && other == RODENTS) {
            return 10;
        }
        if (this == FROST && (other == RODENTS || other == FLIES || other == FLAMES || other == BLOATS)
                || other == FROST && (this == RODENTS || this == FLIES || this == FLAMES)) {
            return 10;
        }
        if ((this == MENDERS || this == MACHINES) && other == RODENTS || this == MACHINES && other == FROST
                || this == FROST && other == MACHINES) {
            return 10;
        }
        if (this == WORMS) {
            return other == CASTERS || other == BATS || other == VERMIN || other == FLOWERS || other == SPIRITS || other == MENDERS
                    ? 80 : 0;
        }
        if (other == WORMS) {
            return this == BLOATS || this == MACHINES || this == VERMIN || this == FLOWERS || this == SPIRITS || this == BATS
                    || this == MENDERS ? 90 : 0;
        }
        if (this == GIANTS && (other == DEAD || other == RAIDERS || other == BLOATS || other == RODENTS || other == FLAMES)
                || other == GIANTS && (this == DEAD || this == RODENTS || this == FLAMES || this == FLIES || this == CASTERS)) {
            return 5;
        }
        if (this == FROST && other == RAIDERS || this == RAIDERS && other == FROST) {
            return 45;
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
        if (this == HELPLESS || this == FRIENDS && other == HELPLESS) {
            return false;
        }
        if (this == FRIENDS || other == FRIENDS) {
            return this != other;
        }
        return this != other && feeling(other) + MOOD_STEP * mood < HOSTILE;
    }
}
