package dev.arcana.staves.engine;

/**
 * When a "with trigger" spell fires the spell(s) it drew.
 * HIT: where it hits something. TIMER: {@link #TIMER_TICKS} after it's cast, wherever it is (or where it hits, if
 * that comes first).
 */
public enum TriggerKind {
    NONE,
    HIT,
    TIMER;

    /** Ticks from cast until a timer trigger releases its payload. Ours, tunable. */
    public static final int TIMER_TICKS = 8;
}
