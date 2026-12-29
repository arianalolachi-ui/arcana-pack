package dev.arcana.perks.engine;

import java.util.Arrays;

/**
 * The perks that deal with shots in the air near a player, in numbers. Lengths are in blocks, times in ticks. The kinds
 * are Noita's; its numbers are for faster shots, more frames and a flat world, so ours differ (docs/PERKS.md).
 */
public final class WardRules {

    /** Nothing beyond this distance concerns any of these perks. */
    public static final double REACH = 8.0;

    public static final double AURA_RADIUS = 5.0;
    private static final double AURA_PUSH = 0.45;
    /** Warding Gaze is that much stronger than Warding Aura, but only this near the line of sight. */
    private static final double GAZE_POWER = 2.5;
    private static final double GAZE_COS = Math.cos(Math.toRadians(15.0));
    /** No push makes a shot faster than this. */
    public static final double TOP_SPEED = 3.0;

    public static final double SLOW_RADIUS = 6.5;
    private static final double SLOW = 0.88;
    private static final double SLOW_MOST = 0.7;
    /** What is this slow already is left alone, or it would hang in the air. */
    public static final double SLOW_ENOUGH = 0.25;

    public static final double BACK_RADIUS = 2.4;
    /** Wider than Noita's: you can't see what you do behind your back. */
    private static final double BACK_COS = Math.cos(Math.toRadians(40.0));

    public static final double PHASE_RADIUS = 1.2;
    public static final double PHASE_JUMP = 2.4;
    /** Noita throws an even coin every frame, so a shot that stays a tick has three chances. */
    private static final double PHASE_MISS = 0.125;

    public static final double DODGE_RADIUS = 2.2;
    public static final double DODGE_JUMP = 9.0;
    public static final int DODGE_WAIT = 43;

    public static final double MOUTH_RADIUS = 2.5;
    public static final int MEAL_WAIT = 53;
    /** How long a meal makes your shots stronger. */
    public static final int FED_TICKS = 100;

    private WardRules() {
    }

    /**
     * How near a shot comes in the tick ahead of it, both given as seen from the player.
     *
     * @param x its place
     * @param u its velocity
     */
    public static double nearest(double x, double y, double z, double u, double v, double w) {
        double speed = u * u + v * v + w * w;
        double t = speed < 1.0E-9 ? 0.0 : Math.clamp(-(x * u + y * v + z * w) / speed, 0.0, 1.0);
        double a = x + u * t;
        double b = y + v * t;
        double c = z + w * t;
        return Math.sqrt(a * a + b * b + c * c);
    }

    /** What Warding Aura adds to a shot's speed each tick, away from the player: more the closer it is. */
    public static double auraPush(double distance, int copies) {
        return distance >= AURA_RADIUS ? 0.0 : AURA_PUSH * copies * (1.0 - distance / AURA_RADIUS);
    }

    /** The same for Warding Gaze. @param cos of the angle between the line of sight and the way to the shot */
    public static double gazePush(double distance, double cos, int copies) {
        return cos < GAZE_COS ? 0.0 : GAZE_POWER * auraPush(distance, copies);
    }

    /** What share of its speed a shot keeps each tick in Thick Air. */
    public static double slow(int copies) {
        return Math.max(SLOW_MOST, Math.pow(SLOW, copies));
    }

    /** Whether something is behind the player's back. @param cos as in {@link #gazePush}, on the level */
    public static boolean behind(double cos) {
        return cos <= -BACK_COS;
    }

    /** The chance that a shot about to touch the player jumps past them instead. */
    public static double phaseChance(int copies) {
        return 1.0 - Math.pow(PHASE_MISS, copies);
    }

    /**
     * An Arcane Bubble: one layer per copy, each a little wider and slower to recharge than the one inside it. A layer
     * stops shots until its charge is used up, and then not again before it is full.
     */
    public static final class Bubble {

        public static final int MOST = 5;
        private static final double RADIUS = 1.4;
        private static final double RADIUS_PER_LAYER = 0.25;
        private static final double FULL = 20.0;
        private static final double RECHARGE = 0.2;

        private final double[] charge = new double[MOST];
        private final boolean[] down = new boolean[MOST];

        public Bubble() {
            Arrays.fill(charge, FULL);
        }

        public static double radius(int layer) {
            return RADIUS + RADIUS_PER_LAYER * layer;
        }

        public void tick() {
            for (int i = 0; i < MOST; i++) {
                charge[i] = Math.min(FULL, charge[i] + RECHARGE / (1.0 + 0.5 * i));
                down[i] &= charge[i] < FULL;
            }
        }

        /** @return the layer that stops a shot this near, or -1. {@code cost} is the damage the shot would do */
        public int stops(double nearest, double cost, int copies) {
            for (int i = Math.min(copies, MOST) - 1; i >= 0; i--) {
                if (!down[i] && nearest <= radius(i)) {
                    charge[i] = Math.max(0.0, charge[i] - cost);
                    down[i] = charge[i] <= 0.0;
                    return i;
                }
            }
            return -1;
        }

        public boolean isDown(int layer) {
            return down[layer];
        }
    }
}
