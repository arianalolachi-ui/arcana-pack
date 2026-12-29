package dev.arcana.materials.sim;

import java.util.Arrays;
import java.util.Locale;

/** Per-tick measurements since the last {@link #reset()}: what the HUD, {@code /arcana sim stats} and M5 need. */
public final class SimStats {
    /**
     * What one tick did.
     *
     * @param simMs   time in the simulation itself
     * @param worldMs time reading and writing chunks and sending packets
     * @param tickMs  the whole server tick, both of these included
     * @param packets section packets, counted once per player
     * @param steps   simulation steps started: 1, or 0 while the budget stretches a step over several ticks
     */
    public record Tick(double simMs, double worldMs, double tickMs, int cells, int writes, int sectionsSent,
                       int packets, int cellsSent, int steps) {
    }

    /** Averages, 95th percentile and worst of one column. */
    public record Summary(double avg, double p95, double max) {
    }

    private static final int COLUMNS = 9;
    /** Ten minutes. */
    public static final int LONG = 12_000;

    private final int keep;
    private final double[][] data;
    private int size;
    private int next;

    /** @param keep how many ticks to remember; after that the oldest are overwritten */
    public SimStats(int keep) {
        this.keep = keep;
        this.data = new double[COLUMNS][Math.min(keep, 256)];
    }

    public void reset() {
        size = 0;
        next = 0;
    }

    public void add(Tick t) {
        if (next == data[0].length && next < keep) {
            int grown = Math.min(keep, next * 2);
            for (int c = 0; c < COLUMNS; c++) {
                data[c] = Arrays.copyOf(data[c], grown);
            }
        }
        if (next == keep) {
            next = 0;
        }
        double[] row = {t.simMs, t.worldMs, t.tickMs, t.cells, t.writes, t.sectionsSent, t.packets, t.cellsSent, t.steps};
        for (int c = 0; c < COLUMNS; c++) {
            data[c][next] = row[c];
        }
        next++;
        size = Math.max(size, next);
    }

    public int ticks() {
        return size;
    }

    public Summary simMs() {
        return summary(0);
    }

    public Summary worldMs() {
        return summary(1);
    }

    public Summary tickMs() {
        return summary(2);
    }

    public Summary cells() {
        return summary(3);
    }

    public Summary writes() {
        return summary(4);
    }

    public Summary sectionsSent() {
        return summary(5);
    }

    public Summary packets() {
        return summary(6);
    }

    public Summary cellsSent() {
        return summary(7);
    }

    /** Simulation speed: 1 when every tick starts a step, less when the budget stretches steps over several ticks. */
    public double speed() {
        return size == 0 ? 1.0 : summary(8).avg;
    }

    private Summary summary(int column) {
        if (size == 0) {
            return new Summary(0, 0, 0);
        }
        double[] sorted = Arrays.copyOf(data[column], size);
        Arrays.sort(sorted);
        double sum = 0;
        for (double v : sorted) {
            sum += v;
        }
        return new Summary(sum / size, sorted[(int) Math.min(size - 1L, Math.round(size * 0.95))], sorted[size - 1]);
    }

    /** Heads the table in DESIGN 7 that {@link #tableRow} fills. */
    public static final String TABLE_HEAD =
            "| Box | Limits | Players | Seconds | Tick ms avg / p95 / max | Sim ms avg / p95 / max "
                    + "| World ms avg / p95 / max | Cells/tick avg / max | Writes/tick avg / max "
                    + "| Packets/tick avg / max | Speed | FPS avg / lowest |\n"
                    + "|---|---|---|---|---|---|---|---|---|---|---|---|";

    /** One row of that table. {@code limits} and {@code fps} are free text. */
    public String tableRow(String box, String limits, int players, String fps) {
        return String.format(Locale.ROOT, "| %s | %s | %d | %.0f | %s | %s | %s | %.0f / %.0f | %.0f / %.0f | %.1f / %.0f | %.0f%% | %s |",
                box, limits, players, size / 20.0, times(tickMs()), times(simMs()), times(worldMs()),
                cells().avg, cells().max, writes().avg, writes().max, packets().avg, packets().max, speed() * 100, fps);
    }

    private static String times(Summary s) {
        return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", s.avg, s.p95, s.max);
    }
}
