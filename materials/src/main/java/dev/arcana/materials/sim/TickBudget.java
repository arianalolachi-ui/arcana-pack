package dev.arcana.materials.sim;

import java.util.function.LongSupplier;

/**
 * What one tick may spend: time, cell updates and changed cells. The simulation stops when any of them runs out and
 * carries on from the same place next tick, so a big spill slows the material down, never the server.
 */
public final class TickBudget {
    private final LongSupplier clock;
    private final long deadline;
    private final int maxCells;
    private final int maxWrites;
    private int cells;
    private int writes;

    /**
     * @param clock     nanosecond clock (a fake one in tests)
     * @param nanos     time allowed from now
     * @param maxCells  most cell updates
     * @param maxWrites most cells left different from the world; each is a block write and an entry in a packet
     */
    public TickBudget(LongSupplier clock, long nanos, int maxCells, int maxWrites) {
        this.clock = clock;
        this.deadline = clock.getAsLong() + nanos;
        this.maxCells = maxCells;
        this.maxWrites = maxWrites;
    }

    public static TickBudget unlimited() {
        return new TickBudget(() -> 0L, 1L, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    void spendCell() {
        cells++;
    }

    /** {@code by} is negative when a cell went back to what the world already has. */
    void spendWrites(int by) {
        writes += by;
    }

    boolean countsSpent() {
        return cells >= maxCells || writes >= maxWrites;
    }

    boolean timeSpent() {
        return clock.getAsLong() - deadline >= 0;
    }

    public boolean writesSpent() {
        return writes >= maxWrites;
    }

    public int cells() {
        return cells;
    }

    public int writes() {
        return writes;
    }
}
