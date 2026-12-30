package dev.arcana.materials.sim;

/**
 * What touching materials does to a creature, in the pack's points (players have 100). The order is Noita's: acid is
 * the worst, molten rock takes less but sets you alight, tainted gas and rock are slow. The numbers are ours.
 */
public final class Contact {
    /** Less of the body than this in a material does nothing: a passing drop. */
    public static final double LEAST = 0.04;
    /** Points a second for wearing {@link Stain#BLIGHTED}. */
    public static final double BLIGHT = 2.5;

    /** Points a second for wearing {@link Stain#ENVENOMED}. */
    public static final double VENOM = 5.0;

    private Contact() {
    }

    /** Points a second for a body fully in it. */
    public static double perSecond(Material m) {
        return switch (m) {
            case ACID -> 30.0;
            case LAVA -> 20.0;
            case TOXIC_GAS -> 6.0;
            case TAINTED_ROCK -> 5.0;
            default -> 0.0;
        };
    }

    /** Points a second with {@code share} of the body in it: half of it is already as bad as all of it. */
    public static double perSecond(Material m, double share) {
        return share < LEAST ? 0.0 : perSecond(m) * Math.min(1.0, share * 2.0);
    }
}
