package dev.arcana.staves.engine;

/**
 * Modifiers accumulated from modifier spells and applied to the projectiles drawn after them.
 * Immutable; every method returns a new instance.
 *
 * @param speedMult    multiplies projectile speed (stacks multiplicatively)
 * @param damageAdd    flat damage added before damageMult
 * @param damageMult   multiplies damage (stacks multiplicatively)
 * @param spreadAddDeg degrees added to the staff's spread (may be negative; the glue clamps at 0)
 * @param lifetimeMult multiplies projectile lifetime
 * @param pierce       how many extra entities a projectile passes through
 */
public record Mods(double speedMult, double damageAdd, double damageMult,
                   double spreadAddDeg, double lifetimeMult, int pierce) {

    public static final Mods NONE = new Mods(1.0, 0.0, 1.0, 0.0, 1.0, 0);

    public Mods scaleSpeed(double f) {
        return new Mods(speedMult * f, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce);
    }

    public Mods addDamage(double d) {
        return new Mods(speedMult, damageAdd + d, damageMult, spreadAddDeg, lifetimeMult, pierce);
    }

    public Mods scaleDamage(double f) {
        return new Mods(speedMult, damageAdd, damageMult * f, spreadAddDeg, lifetimeMult, pierce);
    }

    public Mods addSpread(double deg) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg + deg, lifetimeMult, pierce);
    }

    public Mods scaleLifetime(double f) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult * f, pierce);
    }

    public Mods addPierce(int n) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce + n);
    }
}
