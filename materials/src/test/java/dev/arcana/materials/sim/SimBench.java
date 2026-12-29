package dev.arcana.materials.sim;

import java.util.Arrays;
import java.util.Locale;

/**
 * Times the simulation alone on the test boxes, without Minecraft: no block writes, packets or rendering.
 * {@code ./gradlew :materials:simBench}, or compile the sim folder with plain javac and run this class.
 * Optional arguments: time budget in ms and the write cap (default: no limits).
 */
public final class SimBench {
    /** 30 seconds of game time, like a run of /arcana testbox. */
    private static final int TICKS = 600;

    private SimBench() {
    }

    public static void main(String[] args) {
        double ms = args.length > 0 ? Double.parseDouble(args[0]) : 0;
        int cap = args.length > 1 ? Integer.parseInt(args[1]) : Integer.MAX_VALUE;
        run(TestBox.LAYERS, 32, 16, 0, Integer.MAX_VALUE, false); // warm-up
        run(TestBox.WATER, 32, 16, 0, Integer.MAX_VALUE, false);
        System.out.println(ms > 0 ? "budget " + ms + " ms, write cap " + cap : "no budget");
        System.out.println("box             |  ms avg    p95    max | cells avg     max | writes avg    max | speed | still after");
        for (int[] size : new int[][]{{24, 16}, {48, 16}, {64, 16}, {64, 64}}) {
            for (TestBox kind : TestBox.values()) {
                run(kind, size[0], size[1], ms, cap, true);
            }
        }
    }

    private static void run(TestBox kind, int size, int depth, double ms, int cap, boolean print) {
        FakeWorld world = new FakeWorld(0, 0, 0, size, size, depth);
        for (int y = 0; y < size; y++) {
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < size; x++) {
                    world.set(x, y, z, kind.cell(x, y, z, size, size, depth));
                }
            }
        }
        MaterialSim sim = new MaterialSim(world, 99);
        world.wakeAll(sim);
        double[] times = new double[TICKS];
        long cells = 0;
        long writes = 0;
        int maxCells = 0;
        int maxWrites = 0;
        int asleep = -1;
        for (int t = 0; t < TICKS; t++) {
            long from = System.nanoTime();
            TickBudget b = new TickBudget(System::nanoTime, ms > 0 ? (long) (ms * 1e6) : Long.MAX_VALUE / 4,
                    Integer.MAX_VALUE, cap);
            sim.tick(b, MaterialSim.Area.EVERYWHERE);
            times[t] = (System.nanoTime() - from) / 1e6;
            int w = world.sync(sim);
            cells += b.cells();
            writes += w;
            maxCells = Math.max(maxCells, b.cells());
            maxWrites = Math.max(maxWrites, w);
            if (asleep < 0 && sim.asleep()) {
                asleep = t;
            }
        }
        if (!print) {
            return;
        }
        double[] sorted = times.clone();
        Arrays.sort(sorted);
        System.out.println(String.format(Locale.ROOT, "%-7s %2dx%2dx%2d | %7.2f %6.2f %6.2f | %9d %7d | %10d %6d | %4.0f%% | %s",
                kind, size, size, depth, Arrays.stream(times).average().orElse(0), sorted[(int) (TICKS * 0.95)],
                sorted[TICKS - 1], cells / TICKS, maxCells, writes / TICKS, maxWrites, sim.steps() * 100.0 / TICKS,
                asleep < 0 ? "moving" : asleep + " ticks"));
    }
}
