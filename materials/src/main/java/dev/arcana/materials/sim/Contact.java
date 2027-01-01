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

    /** Points for each shock by electricity. */
    public static final double SHOCK = 5.0;
    /** Ticks between two shocks of the same creature, however much electricity there is around it. */
    public static final int SHOCK_RESTS = 10;
    /** A shock keeps a creature from moving for this many ticks: two thirds of a second, as in Noita. */
    public static final int STUN = 13;
    /** Ticks after that in which another shock hurts but doesn't stun, so there is a way out. */
    public static final int STUN_RESTS = 30;

    /** What a player gets for picking up a block of gold dust: as much as for the smallest kill. */
    public static final int GOLD_IN_A_BLOCK = 10;

    private Contact() {
    }

    /** Points a second for a body fully in it. */
    public static double perSecond(Material m) {
        return switch (m) {
            case ACID -> 30.0;
            case LAVA -> 20.0;
            case TOXIC_GAS -> 6.0;
            case TAINTED_ROCK, SLUDGE_ICE, ACID_ICE, RIME -> 5.0;
            case COLD_VAPOUR -> 4.0;
            default -> 0.0;
        };
    }

    /** Points a second with {@code share} of the body in it: half of it is already as bad as all of it. */
    public static double perSecond(Material m, double share) {
        return share < LEAST ? 0.0 : perSecond(m) * Math.min(1.0, share * 2.0);
    }
}
