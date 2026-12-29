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

    /** Whether one of this herd attacks one of the other on sight. Every herd attacks players. */
    public boolean attacks(Herd other) {
        return switch (this) {
            case RAIDERS -> other == DEAD || other == RODENTS;
            case RODENTS -> other == BATS || other == FLIES;
            default -> false;
        };
    }
}
