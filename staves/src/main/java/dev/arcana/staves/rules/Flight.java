package dev.arcana.staves.rules;

/**
 * How long a player can stay in the air, and how fast they rise: Noita's levitation (docs/DESIGN.md sections 3c and 9).
 * Pure Java, no Minecraft. One per player, ticked 20 times a second on the server and, for the player's own view, on
 * their client.
 *
 * <p>Hold jump in the air to rise. That uses up a charge, which comes back almost at once on the ground and slowly in
 * the air, after a short wait and only while jump is let go. So tapping doesn't stretch a charge: every press costs at
 * least {@link #TAP_TICKS}.
 *
 * <p>The full charge and the speed are parameters, because perks change them.
 */
public final class Flight {

    private static final double TICKS_PER_SECOND = 20.0;

    /** Seconds of rising on a full charge, without perks. */
    public static final double SECONDS = 3.0;
    /** Blocks a second, without perks. */
    public static final double SPEED = 10.0;

    /** Ticks of charge that come back per tick. */
    static final double REFILL_GROUND = 6.0;
    static final double REFILL_AIR = 0.4;
    /** Ticks without rising before the charge comes back in the air. */
    static final int AIR_WAIT = 13;
    /** What a press costs at the least, in ticks of charge. */
    static final int TAP_TICKS = 3;
    /** How much of the gap to full speed closes each tick, so a long fall takes a moment to turn around. */
    static final double CATCH = 0.6;

    /** In ticks. Below zero: not known yet, which means full. */
    private double left = -1.0;
    private double full = SECONDS * TICKS_PER_SECOND;
    private boolean rising;
    /** Ran dry with jump held: jump has to be let go first. */
    private boolean spent;
    private int tap;
    private int rest = AIR_WAIT;

    /**
     * One tick.
     *
     * @param seconds  how long a full charge lasts for this player
     * @param jumpHeld the jump key is down
     * @param canRise  false where jump means something else: in water, on a ladder, riding, flying in Creative
     */
    public void tick(double seconds, boolean jumpHeld, boolean onGround, boolean canRise) {
        tick(seconds, 1.0, jumpHeld, onGround, canRise);
    }

    /** @param airRefill how many times as fast as usual the charge comes back in the air */
    public void tick(double seconds, double airRefill, boolean jumpHeld, boolean onGround, boolean canRise) {
        full = Math.max(0.0, seconds * TICKS_PER_SECOND);
        if (left < 0.0 || left > full) {
            left = full;
        }
        if (!jumpHeld || onGround) {
            spent = false;
        }
        boolean before = rising;
        rising = jumpHeld && canRise && !onGround && !spent && left > 0.0;
        if (rising) {
            if (!before) {
                tap = TAP_TICKS;
            }
            tap--;
            rest = 0;
            use(1.0);
            spent = left <= 0.0;
        } else if (onGround) {
            tap = 0;
            left = Math.min(full, left + REFILL_GROUND);
        } else {
            use(Math.max(0, tap)); // let go early: pay for the rest of the press
            tap = 0;
            rest++;
            if (rest > AIR_WAIT && !jumpHeld) {
                left = Math.min(full, left + REFILL_AIR * airRefill);
            }
        }
    }

    private void use(double ticks) {
        left = Math.max(0.0, left - ticks);
    }

    /**
     * The upward speed for this tick, in blocks a tick, while {@link #rising}. Whoever is already faster, thrown up by
     * a blast for example, is not slowed down.
     *
     * @param speed blocks a second at full speed, for this player
     */
    public static double rise(double upward, double speed) {
        double wanted = speed / TICKS_PER_SECOND;
        return upward >= wanted ? upward : upward + (wanted - upward) * CATCH;
    }

    public boolean rising() {
        return rising;
    }

    public boolean isFull() {
        return left < 0.0 || left >= full;
    }

    /** From 0, empty, to 1, full. */
    public double share() {
        return left < 0.0 ? 1.0 : full <= 0.0 ? 0.0 : left / full;
    }

    public double secondsLeft() {
        return (left < 0.0 ? full : left) / TICKS_PER_SECOND;
    }

    /** Sets the charge, never above full. Whoever ran dry and still holds jump rises again at once. */
    public void setSecondsLeft(double seconds) {
        left = Math.max(0.0, Math.min(full, seconds * TICKS_PER_SECOND));
        spent = left <= 0.0;
    }
}
