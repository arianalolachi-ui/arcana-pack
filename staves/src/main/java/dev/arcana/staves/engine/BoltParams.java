package dev.arcana.staves.engine;

/**
 * Base numbers for a bolt-style projectile. Pure data: the Minecraft side turns these into a
 * server-simulated bolt drawn with particles (no custom entity or renderer).
 *
 * @param speed         blocks per tick
 * @param lifetimeTicks ticks before the bolt fizzles out
 * @param damage        base damage in half-hearts
 * @param gravity       downward acceleration per tick (0 = flies straight)
 * @param igniteSeconds seconds of burning applied to what it hits (0 = none)
 * @param particle      key mapped to a vanilla particle in the Minecraft glue
 */
public record BoltParams(double speed, int lifetimeTicks, double damage, double gravity,
                         int igniteSeconds, String particle) {
}
