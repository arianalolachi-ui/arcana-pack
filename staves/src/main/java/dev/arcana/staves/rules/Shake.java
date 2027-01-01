package dev.arcana.staves.rules;

/**
 * How the picture shakes: it jumps a little up, down and sideways, less and less, and never leans. Pure Java, for the client
 * and the self-test. Strengths are on Noita's scale (its GameScreenshake and camera_shake): 10 is a small blast, 50 a bomb,
 * 150 the gods. How long one lasts is in Noita's engine and not in its files, so the fading here is ours.
 */
public final class Shake {

    /** No jump is further than this many degrees, however strong. */
    public static final double MOST = 2.4;
    private static final double HALF = 50.0;
    private static final double FADE = 0.25;
    /** Weaker than this nobody sees it. */
    private static final double LEAST = 1.0;
    /** Seconds from one jump to the next. */
    private static final double JUMP = 0.035;
    /** Blocks: up to NEAR a blast shakes in full, at FAR not at all. */
    private static final double NEAR = 6.0;
    private static final double FAR = 48.0;

    private Shake() {
    }

    /** What is left of a shake after so many seconds. The strong ones last longer: about a second for the gods. */
    public static double left(double strength, double seconds) {
        double left = strength * Math.exp(-Math.max(0.0, seconds) / FADE);
        return left < LEAST ? 0.0 : left;
    }

    /** How far the picture jumps at this strength, in degrees. */
    public static double degrees(double strength) {
        return strength <= 0.0 ? 0.0 : MOST * strength / (strength + HALF);
    }

    /** What a blast of this radius in blocks does to someone this far away. The smallest bolts don't shake anything. */
    public static double ofBlast(double radius, double distance) {
        double strength = radius < 1.0 ? 0.0 : Math.min(60.0, 5.0 * Math.pow(radius, 1.6));
        return strength * Math.clamp((FAR - distance) / (FAR - NEAR), 0.0, 1.0);
    }

    /** Where the picture is at a time, sideways and up, each from -1 to 1. From one jump to the next it changes sides. */
    public static double[] place(double seconds) {
        double jumps = seconds / JUMP;
        long n = (long) Math.floor(jumps);
        double part = jumps - n;
        return new double[]{side(n, 1) * (1 - part) + side(n + 1, 1) * part, side(n, 2) * (1 - part) + side(n + 1, 2) * part};
    }

    /** Up and down take turns; sideways does so half as often, so that it isn't one line. */
    private static double side(long n, int axis) {
        long h = (n * 0x9E3779B97F4A7C15L) ^ (axis * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        double size = 0.5 + 0.5 * ((h >>> 40) / (double) (1 << 24));
        return Math.floorMod(axis == 1 ? Math.floorDiv(n, 2L) : n, 2L) == 0 ? size : -size;
    }
}
