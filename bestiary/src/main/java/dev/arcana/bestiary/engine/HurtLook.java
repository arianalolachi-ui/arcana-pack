package dev.arcana.bestiary.engine;

import java.util.Objects;

/**
 * What being hurt looks like on the player's own screen. The shape is Noita's (docs/DESIGN.md section 9): a hit turns the
 * picture red for a moment, more so the farther from the middle, and little health left glows in the corners all the time.
 * Nothing blinks or shakes. How strong and how long is ours.
 */
public final class HurtLook {

    /** A hit of this many points shows as strongly as any. */
    public static final double FULL_HIT = 30.0;
    /** The least a hit shows: fire and poison take a point at a time and shouldn't flicker much. */
    public static final double LEAST = 0.35;
    public static final double FADE_SECONDS = 0.5;
    /** The glow when health has just become low; it grows from there to 1 with none left. */
    public static final double LOW_FROM = 0.55;

    /** After a change of shape the new health may come this much later. */
    private static final double SETTLES_SECONDS = 0.5;
    private static final double LONGEST_FRAME = 0.1;

    private HurtLook() {
    }

    /** Watches one player's health from frame to frame, and tells a hit from becoming someone else. */
    public static final class Eye {

        private double health;
        private String shape;
        private double red;
        private double settling;

        /** @param shape what they are, or null for themselves */
        public Eye(double health, String shape) {
            this.health = health;
            this.shape = shape;
        }

        /** How strong the red is now, after so many seconds. */
        public double see(double now, String shapeNow, double seconds) {
            red = fade(red, seconds);
            settling -= Math.min(seconds, LONGEST_FRAME);
            if (!Objects.equals(shape, shapeNow)) {
                shape = shapeNow;
                settling = SETTLES_SECONDS;
            }
            if (now != health && settling > 0.0) {
                settling = 0.0; // the other shape's health, more or less than before; whatever comes next is a hit again
            } else {
                red = hit(red, health - now);
            }
            health = now;
            return red;
        }
    }

    /** How strong the red is after losing this many points, from 0 to 1. A small hit doesn't weaken the red of a big one. */
    public static double hit(double red, double lost) {
        return lost <= 0.0 ? red : Math.max(red, Math.clamp(lost / FULL_HIT, LEAST, 1.0));
    }

    public static double fade(double red, double seconds) {
        return Math.max(0.0, red - seconds / FADE_SECONDS);
    }

    /**
     * The glow in the corners, from 0 to 1. It starts where the health bar starts to warn: at so many points and not at a share
     * of the maximum, as in Noita. So a sheep, who never has more than that, always sees it.
     */
    public static double low(double health) {
        if (health > PlayerRules.LOW_HEALTH) {
            return 0.0;
        }
        return LOW_FROM + (1.0 - LOW_FROM) * (1.0 - Math.max(0.0, health) / PlayerRules.LOW_HEALTH);
    }
}
