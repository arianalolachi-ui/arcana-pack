package dev.arcana.staves.engine;

/**
 * Modifiers accumulated from modifier spells and applied to the projectiles drawn after them.
 * Immutable; every method returns a new instance.
 *
 * @param speedMult     multiplies projectile speed (stacks multiplicatively)
 * @param damageAdd     flat damage added before damageMult
 * @param damageMult    multiplies damage (stacks multiplicatively)
 * @param spreadAddDeg  degrees added to the staff's spread (may be negative; the glue clamps at 0)
 * @param lifetimeMult  multiplies projectile lifetime
 * @param pierce        how many extra entities a projectile passes through
 * @param bounces       extra times a projectile bounces off blocks
 * @param homing        how strongly a projectile turns toward the nearest foe (0 = not at all)
 * @param accel         speed multiplier per tick while flying (1 = steady)
 * @param explosionAdd  blocks added to the explosion radius (a projectile with any radius explodes on impact)
 * @param critChance    chance (0..1) that a hit is a critical one
 * @param fireTrail     the projectile sets fire along its path
 * @param addTrigger    turns the next projectile into one with this trigger (NONE = no change); used up by it
 */
public record Mods(double speedMult, double damageAdd, double damageMult, double spreadAddDeg, double lifetimeMult,
                   int pierce, int bounces, double homing, double accel, double explosionAdd, double critChance,
                   boolean fireTrail, TriggerKind addTrigger) {

    public static final Mods NONE = new Mods(1.0, 0.0, 1.0, 0.0, 1.0, 0, 0, 0.0, 1.0, 0.0, 0.0, false,
            TriggerKind.NONE);

    public Mods scaleSpeed(double f) {
        return new Mods(speedMult * f, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addDamage(double d) {
        return new Mods(speedMult, damageAdd + d, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods scaleDamage(double f) {
        return new Mods(speedMult, damageAdd, damageMult * f, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addSpread(double deg) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg + deg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods scaleLifetime(double f) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult * f, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addPierce(int n) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce + n, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addBounces(int n) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces + n, homing,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addHoming(double h) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing + h,
                accel, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods scaleAccel(double f) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel * f, explosionAdd, critChance, fireTrail, addTrigger);
    }

    public Mods addExplosion(double r) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd + r, critChance, fireTrail, addTrigger);
    }

    public Mods addCrit(double c) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance + c, fireTrail, addTrigger);
    }

    public Mods withFireTrail() {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, true, addTrigger);
    }

    public Mods withAddTrigger(TriggerKind t) {
        return new Mods(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces, homing,
                accel, explosionAdd, critChance, fireTrail, t);
    }
}
