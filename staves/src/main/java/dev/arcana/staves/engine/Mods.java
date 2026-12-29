package dev.arcana.staves.engine;

/**
 * Modifiers accumulated from the modifier spells of a shot and applied to every projectile of that shot.
 * Immutable; every method returns a new instance.
 *
 * @param speedMult     multiplies projectile speed (stacks multiplicatively)
 * @param damageAdd     flat damage added before damageMult
 * @param damageMult    multiplies damage, blasts included, and widens blasts too (stacks multiplicatively)
 * @param spreadAddDeg  degrees added to the staff's spread (may be negative; the glue clamps at 0)
 * @param lifetimeMult  multiplies projectile lifetime
 * @param pierce        how many extra entities a projectile passes through
 * @param bounces       extra times a projectile bounces off blocks
 * @param homing        how strongly a projectile turns toward the nearest foe (0 = not at all)
 * @param accel         speed multiplier per tick while flying (1 = steady)
 * @param explosionAdd  blocks added to the explosion radius (a projectile with any radius explodes on impact)
 * @param critChance    chance (0..1) that a hit is a critical one
 * @param fireTrail     the projectile sets fire along its path
 * @param lifetimeAdd   ticks added to projectile lifetime, after lifetimeMult
 * @param knockback     extra push on what a projectile hits (0.5 is about one level of vanilla Knockback)
 * @param returning     how strongly a projectile is pulled back to its caster, in blocks per tick, every tick
 *                      (0 = not at all)
 */
public record Mods(double speedMult, double damageAdd, double damageMult, double spreadAddDeg, double lifetimeMult,
                   int pierce, int bounces, double homing, double accel, double explosionAdd, double critChance,
                   boolean fireTrail, int lifetimeAdd, double knockback, double returning) {

    public static final Mods NONE = new Mods(1.0, 0.0, 1.0, 0.0, 1.0, 0, 0, 0.0, 1.0, 0.0, 0.0, false,
            0, 0.0, 0.0);

    public Mods scaleSpeed(double f) {
        return new Mods(speedMult * f, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addDamage(double d) {
        return new Mods(speedMult, damageAdd + d, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods scaleDamage(double f) {
        return new Mods(speedMult, damageAdd, damageMult * f, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addSpread(double deg) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg + deg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods scaleLifetime(double f) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult * f, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addPierce(int n) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce + n, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addBounces(int n) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces + n, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addHoming(double h) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing + h,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods scaleAccel(double f) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel * f, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addExplosion(double r) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd + r, critChance, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods addCrit(double c) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance + c, fireTrail, lifetimeAdd, knockback, returning);
    }

    public Mods withFireTrail() {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, true, lifetimeAdd, knockback, returning);
    }

    public Mods addLifetime(int ticks) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd + ticks, knockback, returning);
    }

    public Mods addKnockback(double k) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback + k, returning);
    }

    public Mods addReturning(double pull) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback, returning + pull);
    }
}
