package dev.arcana.materials.sim;

/**
 * What a magic liquid does to whoever wears a stain of it or has drunk it. What they are is Noita's; how strong they
 * are is ours, where Noita keeps the number in its compiled engine or has worlds of another size.
 */
public enum Power {
    /** Lands somewhere else every now and then. */
    BLINK,
    /** Hits much harder; enemies go for each other too. */
    RAGE,
    /** Enemies fight on the players' side. */
    CHARM,
    /** Nobody goes for them, as long as nothing else is on their skin. */
    VEIL,
    /** Doesn't know left from right; enemies don't know friend from foe. */
    MUDDLE,
    HASTE,
    LIFT,
    /** Nothing hurts. */
    WARD,
    /** Staffs charge faster. */
    MANA,
    MEND,
    /** Everything hurts more. */
    WEAK;

    /** Times the damage dealt, and taken. */
    public static final double RAGE_DEALS = 2.0;
    public static final double WEAK_TAKES = 1.5;
    /** Share added to walking and rising speed; the second is Noita's own number. */
    public static final double HASTE_ADDS = 0.8;
    public static final double LIFT_ADDS = 0.75;
    /** Points of health a second; players have 100. */
    public static final double MENDS = 3.0;
    /** Staffs charge this many times as fast on top. */
    public static final double MANA_ADDS = 3.0;
    /** Seconds between two jumps: at least, and on average after that. */
    public static final double BLINK_RESTS = 4.0;
    public static final double BLINK_WAITS = 3.0;
    /** Blocks. */
    public static final double BLINK_LEAST = 6.0;
    public static final double BLINK_MOST = 24.0;

    /** For a set of powers in one number. */
    public int bit() {
        return 1 << ordinal();
    }

    /** What these stains give, as {@link #bit}s. */
    public static int of(Stains stains) {
        int powers = 0;
        int counting = 0;
        for (Stain s : Stain.values()) {
            if (stains.has(s)) {
                counting++;
                powers |= s.powers();
            }
        }
        return counting > 1 ? powers & ~VEIL.bit() : powers;
    }

    public boolean in(int powers) {
        return (powers & bit()) != 0;
    }

    /** What a hit does in the end. */
    public static double damage(double points, int attacker, int victim) {
        if (WARD.in(victim)) {
            return 0.0;
        }
        return points * (RAGE.in(attacker) ? RAGE_DEALS : 1.0) * (WEAK.in(victim) ? WEAK_TAKES : 1.0);
    }
}
