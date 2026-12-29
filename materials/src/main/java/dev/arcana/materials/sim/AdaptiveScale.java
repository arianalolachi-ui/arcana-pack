package dev.arcana.materials.sim;

/**
 * Shrinks the per-tick budget when the whole server tick gets slow, whatever the cause, and lets it grow back.
 * Under {@link #COMFORT_MS} it grows, over {@link #STRAIN_MS} it shrinks, in between it holds.
 */
public final class AdaptiveScale {
    /** The M5 target for a tick with two players. */
    public static final double COMFORT_MS = 25.0;
    public static final double STRAIN_MS = 35.0;
    public static final double FLOOR = 0.1;
    private static final double SHRINK = 0.85;
    private static final double GROW = 0.02;

    private boolean enabled = true;
    private double scale = 1.0;

    /** Call once per tick with the server's recent tick time. */
    public double update(double tickMs) {
        if (!enabled) {
            scale = 1.0;
        } else if (tickMs > STRAIN_MS) {
            scale = Math.max(FLOOR, scale * SHRINK);
        } else if (tickMs < COMFORT_MS) {
            scale = Math.min(1.0, scale + GROW);
        }
        return scale;
    }

    public double scale() {
        return scale;
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            scale = 1.0;
        }
    }
}
