package dev.arcana.staves.engine;

/**
 * Base numbers for a bolt-style projectile. Pure data: the Minecraft side turns these into a
 * server-simulated bolt drawn with particles (no custom entity or renderer).
 *
 * @param speed           blocks per tick
 * @param lifetimeTicks   ticks before the bolt fizzles out
 * @param damage          base damage in half-hearts
 * @param gravity         downward acceleration per tick (0 = flies straight)
 * @param igniteSeconds   seconds of burning applied to what it hits (0 = none)
 * @param particle        key mapped to a vanilla particle in the Minecraft glue
 * @param bounces         times it bounces off blocks before stopping on one
 * @param explosion       explosion radius in blocks on impact (0 = none)
 * @param explodeOnExpire also explodes when its lifetime runs out (a bomb's fuse)
 * @param effect          what else it does where it lands
 * @param effectPower     strength of the effect (for DIG: radius in blocks)
 */
public record BoltParams(double speed, int lifetimeTicks, double damage, double gravity, int igniteSeconds,
                         String particle, int bounces, double explosion, boolean explodeOnExpire, Effect effect,
                         double effectPower) {

    /** Something a bolt does besides damage. */
    public enum Effect {
        NONE,
        /** Breaks soft blocks (not harder than deepslate) within effectPower blocks of where it lands. */
        DIG,
        /** Moves the caster to where it lands (or where it fizzles out). */
        TELEPORT
    }

    public BoltParams(double speed, int lifetimeTicks, double damage, double gravity, int igniteSeconds,
                      String particle) {
        this(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, 0, 0.0, false, Effect.NONE, 0.0);
    }

    public BoltParams bounce(int n) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, n, explosion,
                explodeOnExpire, effect, effectPower);
    }

    public BoltParams explode(double radius, boolean onExpire) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, radius,
                onExpire, effect, effectPower);
    }

    public BoltParams effect(Effect e, double power) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, e, power);
    }
}
