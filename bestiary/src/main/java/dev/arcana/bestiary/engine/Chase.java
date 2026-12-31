package dev.arcana.bestiary.engine;

/**
 * How a Wroth Keeper comes after someone, after Noita's: once it has seen them it goes straight at them, through whatever is
 * in between and faster the further they are, and eats what is around it. Close by it flies like the others.
 */
public final class Chase {

    /** It starts when it sees someone this close, */
    public static final double SEES = 17.0;
    /** or when they are this close, seen or not. */
    public static final double FEELS = 5.5;
    /** Closer than this it doesn't rush, */
    public static final double NEAR = 4.4;
    /** and further than this it has lost them. */
    public static final double LOST = 67.0;
    /** How far around it things vanish, and which share of them each time. */
    public static final double EATS = 4.4;
    public static final double EATS_SHARE = 0.6;
    public static final int EATS_EVERY = 4;

    private static final double FAR = 28.0;
    private static final double SLOW = 0.17;
    private static final double FAST = 0.33;

    private Chase() {
    }

    public static boolean starts(double distance, boolean sees) {
        return distance < FEELS || sees && distance <= SEES;
    }

    /** Blocks per tick straight at someone this far away, or 0 if it doesn't rush. */
    public static double speed(double distance) {
        if (distance < NEAR || distance > LOST) {
            return 0.0;
        }
        return SLOW + (FAST - SLOW) * Math.min(1.0, (distance - NEAR) / (FAR - NEAR));
    }

    /** Whether it can eat a block this hard, on Minecraft's scale: all but what nothing breaks. */
    public static boolean eats(double hardness) {
        return hardness >= 0.0;
    }
}
