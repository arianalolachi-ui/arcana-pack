package dev.arcana.bestiary.engine;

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

    private HurtLook() {
    }

    /** How strong the red is after losing this many points, from 0 to 1. A small hit doesn't weaken the red of a big one. */
    public static double hit(double red, double lost) {
        return lost <= 0.0 ? red : Math.max(red, Math.clamp(lost / FULL_HIT, LEAST, 1.0));
    }

    public static double fade(double red, double seconds) {
        return Math.max(0.0, red - seconds / FADE_SECONDS);
    }

    /** The glow in the corners, from 0 to 1. It starts where the health bar starts to warn. */
    public static double low(double health) {
        if (health > PlayerRules.LOW_HEALTH) {
            return 0.0;
        }
        return LOW_FROM + (1.0 - LOW_FROM) * (1.0 - Math.max(0.0, health) / PlayerRules.LOW_HEALTH);
    }
}
