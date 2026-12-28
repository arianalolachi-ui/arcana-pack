package dev.arcana.bestiary.engine;

/**
 * Health points of a player or an enemy, on one shared scale where a fresh player has 100. Immutable: a hit or a heal
 * gives a new value. There is no brief immunity after a hit (Noita has none), so every pellet of a volley counts.
 *
 * @param current points left, from 0 (dead) to max
 * @param max     points when unhurt
 */
public record Health(double current, double max) {

    /** What a hit did: the health after it, the points it took, and whether it was the killing blow. */
    public record Hit(Health after, double dealt, boolean killed) {
    }

    public Health {
        if (!(max > 0.0) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max health must be a positive number: " + max);
        }
        current = current > 0.0 ? Math.min(current, max) : 0.0;
    }

    public static Health full(double max) {
        return new Health(max, max);
    }

    public boolean dead() {
        return current <= 0.0;
    }

    /** 0 to 1, for a health bar. */
    public double fraction() {
        return current / max;
    }

    /** Takes a hit. The amount is before resistances; a negative one does nothing. The dead can't be hit again. */
    public Hit hit(DamageType type, double amount, Resistances resistances) {
        double factor = resistances.factor(type);
        if (dead() || !(amount > 0.0) || factor == 0.0) {
            return new Hit(this, 0.0, false);
        }
        Health after = new Health(current - amount * factor, max);
        return new Hit(after, current - after.current, after.dead());
    }

    /** Gives points back, up to the maximum. It does not revive the dead. */
    public Health heal(double amount) {
        return dead() || !(amount > 0.0) ? this : new Health(current + amount, max);
    }
}
