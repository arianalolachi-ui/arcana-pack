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
    FLAMES;

    /** Whether one of this herd attacks one of the other on sight. Every herd attacks players. */
    public boolean attacks(Herd other) {
        return switch (this) {
            case RAIDERS -> other == DEAD || other == RODENTS;
            case RODENTS -> other == BATS || other == FLIES || other == FLAMES;
            case FLAMES -> other == RODENTS;
            default -> false;
        };
    }
}
