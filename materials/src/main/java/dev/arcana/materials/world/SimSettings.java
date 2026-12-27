package dev.arcana.materials.world;

/** What {@code /arcana sim} can change. Not saved: a restart goes back to these values. */
public final class SimSettings {
    public static final double DEFAULT_BUDGET_MS = 2.0;
    public static final int DEFAULT_WRITE_CAP = 4096;
    public static final int DEFAULT_RADIUS = 48;

    /** Time the simulation may take per server tick, all dimensions together. */
    public double budgetMs = DEFAULT_BUDGET_MS;
    /** Most cell updates per tick; the time budget normally runs out first. */
    public int cellCap = 50_000;
    /** Most blocks changed per tick. Every one is written, sent to each player and drawn again. */
    public int writeCap = DEFAULT_WRITE_CAP;
    /** Sections this close to a player are simulated, in blocks. */
    public int radius = DEFAULT_RADIUS;
    /** A busy section is sent to players at most once in this many ticks, so clients don't rebuild it every tick. */
    public int resendTicks = 2;
    public boolean paused;
}
