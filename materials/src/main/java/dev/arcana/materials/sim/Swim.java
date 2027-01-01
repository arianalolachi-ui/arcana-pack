package dev.arcana.materials.sim;

/**
 * How liquids slow, lift and carry a body: Noita's way (docs/DESIGN.md section 9). There, being in a liquid takes the same
 * share of the speed away every frame whichever liquid it is, and lets a body rise a little when nothing else moves it.
 * All speeds are blocks a tick.
 */
public final class Swim {
    /** Less of the body than this in a liquid changes nothing: a puddle. */
    public static final double LEAST = 0.12;
    /** What is left of the speed after a tick in it. On the ground that comes to 85% of walking, in the air to 40%. */
    static final double KEEPS = 0.86;
    /** From this share under on, it slows as much as it can. */
    private static final double WADES = 0.4;

    /** How much of its weight a liquid carries: more than all of it, so a player rises. */
    public static final double FLOATS = 1.2;
    /** One who wants to dive. */
    public static final double DIVES = 0.7;
    /** Who neither rises nor sinks, like Noita's mages; and who is heavy, so that it walks along the bottom. */
    public static final double HOVERS = 1.0;
    public static final double SINKS = 0.8;
    /** It carries nothing up to this share under, and all it can from this much more on: a floating body looks out. */
    private static final double CARRIES_FROM = 0.5;
    private static final double CARRIES_WITHIN = 0.3;

    /** Deep for who stands in it: more than one block of liquid is for a player (0.56) or a zombie (0.51). */
    private static final double DEEP = 0.6;

    /** Push of a liquid running off as steeply as can be. */
    static final double CARRIES = 0.03;
    /** Eighths a cell may be fuller than the one beside it without any flow: resting liquid is never quite level. */
    private static final int LEVEL = 1;
    /** This much more than that is as steep as it gets: running liquid soon evens out. */
    private static final double STEEP = 3.0;

    private Swim() {
    }

    /** What glue leaves of every move, sideways and up or down: a crawl on foot, and hardly a hop. */
    public static final double STICKS = 0.35;
    public static final double STICKS_UP = 0.5;

    /** What is left of a body's speed after a tick with this share of it in a liquid. */
    public static double keeps(double share) {
        return share < LEAST ? 1.0 : 1.0 - (1.0 - KEEPS) * Math.min(1.0, share / WADES);
    }

    /**
     * What to add to the upward speed, before the liquid slows it.
     *
     * @param weight      what gravity took from it this tick
     * @param coefficient one of the above
     */
    public static double lift(double share, double weight, double coefficient) {
        return weight * coefficient * Math.clamp((share - CARRIES_FROM) / CARRIES_WITHIN, 0.0, 1.0);
    }

    /** Whether an edge it is pressed against helps it up: not one who just stands in the shallows, who can jump. */
    public static boolean climbs(double share, boolean stands) {
        return share >= (stands ? DEEP : LEAST);
    }

    /**
     * How hard a cell pushes toward the one beside it.
     *
     * @param amount how full it is, in eighths
     * @param beside how full the other is: 0 for air, -1 for anything the liquid can't flow into
     */
    public static double push(int amount, int beside) {
        int fall = amount - beside;
        return beside < 0 || fall <= LEVEL ? 0.0 : CARRIES * Math.min(1.0, (fall - LEVEL) / STEEP);
    }
}
