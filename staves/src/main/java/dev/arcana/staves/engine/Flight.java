package dev.arcana.staves.engine;

/**
 * How a bolt flies and touches things, beyond the basics in {@link BoltParams}. Most bolts are {@link #PLAIN}.
 *
 * @param accel     speed multiplier per tick (below 1 the air slows it, above 1 it speeds up)
 * @param pierce    creatures it passes through before one stops it ({@link #ENDLESS}: none does)
 * @param size      blocks added around its path when it looks for a creature to hit
 * @param count     bolts one cast makes
 * @param fanDeg    spread of its own in degrees, on top of the staff's, so that several bolts part
 * @param rehit     ticks until it can hurt the same creature again (0 = never)
 * @param knockback push on what it hits (0.5 is about one level of vanilla Knockback)
 * @param homing    how strongly it turns toward the nearest foe
 */
public record Flight(double accel, int pierce, double size, int count, double fanDeg, int rehit, double knockback,
                     double homing) {

    /** {@link #pierce} of a bolt that no creature stops. */
    public static final int ENDLESS = 1000;

    public static final Flight PLAIN = new Flight(1.0, 0, 0.0, 1, 0.0, 0, 0.0, 0.0);

    public Flight accel(double perTick) {
        return new Flight(perTick, pierce, size, count, fanDeg, rehit, knockback, homing);
    }

    public Flight pierce(int creatures) {
        return new Flight(accel, creatures, size, count, fanDeg, rehit, knockback, homing);
    }

    public Flight size(double blocks) {
        return new Flight(accel, pierce, blocks, count, fanDeg, rehit, knockback, homing);
    }

    /** One cast makes {@code bolts} bolts, each somewhere in a cone of {@code degrees}. */
    public Flight volley(int bolts, double degrees) {
        return new Flight(accel, pierce, size, bolts, degrees, rehit, knockback, homing);
    }

    public Flight rehit(int ticks) {
        return new Flight(accel, pierce, size, count, fanDeg, ticks, knockback, homing);
    }

    public Flight knockback(double push) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, push, homing);
    }

    public Flight homing(double strength) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, strength);
    }
}
