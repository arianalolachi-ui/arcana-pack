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
 * @param rests     it is a thing, not magic: it tumbles, comes to rest on the ground, can be kicked, and touches nobody
 * @param ghost     flies through blocks and creatures alike; what it does, its {@link Area} does
 * @param instant   lives its whole life in the tick it's cast, like a flash of lightning
 * @param growth    blocks added to its size every tick
 * @param reckless  once it has left the caster's hand it can hurt them too
 * @param runs      blocks a tick at which a thing ({@code rests}) goes on along the ground, the way it was cast
 */
public record Flight(double accel, int pierce, double size, int count, double fanDeg, int rehit, double knockback,
                     double homing, boolean rests, boolean ghost, boolean instant, double growth,
                     boolean reckless, double runs) {

    /** {@link #pierce} of a bolt that no creature stops. */
    public static final int ENDLESS = 1000;

    public static final Flight PLAIN = new Flight(1.0, 0, 0.0, 1, 0.0, 0, 0.0, 0.0, false, false,
            false, 0.0, false, 0.0);

    public Flight accel(double perTick) {
        return new Flight(perTick, pierce, size, count, fanDeg, rehit, knockback, homing, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight pierce(int creatures) {
        return new Flight(accel, creatures, size, count, fanDeg, rehit, knockback, homing, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight size(double blocks) {
        return new Flight(accel, pierce, blocks, count, fanDeg, rehit, knockback, homing, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight rehit(int ticks) {
        return new Flight(accel, pierce, size, count, fanDeg, ticks, knockback, homing, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight knockback(double push) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, push, homing, rests, ghost, instant, growth, reckless, runs);
    }

    public Flight homing(double strength) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, strength, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight growth(double perTick) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, homing, rests, ghost, instant,
                perTick, reckless, runs);
    }

    /** One cast makes {@code bolts} bolts, each somewhere in a cone of {@code degrees}. */
    public Flight volley(int bolts, double degrees) {
        return new Flight(accel, pierce, size, bolts, degrees, rehit, knockback, homing, rests, ghost, instant,
                growth, reckless, runs);
    }

    public Flight resting() {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, homing, true, ghost, instant, growth, reckless, runs);
    }

    public Flight ghostly() {
        return new Flight(accel, ENDLESS, size, count, fanDeg, rehit, knockback, homing, rests, true, instant,
                growth, reckless, runs);
    }

    public Flight atOnce() {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, homing, rests, ghost, true, growth, reckless, runs);
    }

    public Flight recklessly() {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, homing, rests, ghost, instant, growth,
                true, runs);
    }

    /** A thing that doesn't lie where it lands, but goes on along the ground. */
    public Flight running(double perTick) {
        return new Flight(accel, pierce, size, count, fanDeg, rehit, knockback, homing, true, ghost, instant, growth,
                reckless, perTick);
    }
}
