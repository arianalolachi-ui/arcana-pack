package dev.arcana.world.engine;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/** Checks of the run layout, without Minecraft: {@code ./gradlew :world:worldSelfTest}. */
public final class WorldSelfTest {

    private static final int SEEDS = 40;
    private static int checks;
    private static int failures;

    private static synchronized void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + what);
        }
    }

    /** All blocks of a run, for walking around in. */
    private static final class Grid {
        private final byte[][] columns = new byte[Descent.WIDTH / 16 * Descent.DEPTH / 16][];

        Grid(RunPlan plan) {
            for (int cx = 0; cx < Descent.WIDTH / 16; cx++) {
                for (int cz = 0; cz < Descent.DEPTH / 16; cz++) {
                    columns[cx * (Descent.DEPTH / 16) + cz] = plan.column(cx, cz);
                }
            }
        }

        Mat at(int x, int y, int z) {
            if (x < 0 || z < 0 || x >= Descent.WIDTH || z >= Descent.DEPTH || y < Descent.MIN_Y || y >= Descent.MAX_Y) {
                return Mat.DENSE;
            }
            return RunPlan.read(columns[(x >> 4) * (Descent.DEPTH / 16) + (z >> 4)], x & 15, y, z & 15);
        }

        boolean fits(int x, int y, int z) {
            return at(x, y, z) == Mat.AIR && at(x, y + 1, z) == Mat.AIR;
        }

        /** Everywhere a flying player two blocks tall gets to. */
        boolean[] reach(int x, int y, int z) {
            boolean[] seen = new boolean[Descent.WIDTH * Descent.DEPTH * Descent.HEIGHT];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            if (fits(x, y, z)) {
                seen[id(x, y, z)] = true;
                queue.add(new int[]{x, y, z});
            }
            int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            while (!queue.isEmpty()) {
                int[] p = queue.poll();
                for (int[] s : steps) {
                    int nx = p[0] + s[0];
                    int ny = p[1] + s[1];
                    int nz = p[2] + s[2];
                    if (ny < Descent.MAX_Y - 1 && fits(nx, ny, nz) && !seen[id(nx, ny, nz)]) {
                        seen[id(nx, ny, nz)] = true;
                        queue.add(new int[]{nx, ny, nz});
                    }
                }
            }
            return seen;
        }

        static int id(int x, int y, int z) {
            return ((y - Descent.MIN_Y) * Descent.DEPTH + z) * Descent.WIDTH + x;
        }
    }

    public static void main(String[] args) throws InterruptedException {
        frame();
        sameSeedSameRun();
        cost();
        // Every seed is a world of its own, so a few can be walked at the same time.
        Thread[] walkers = new Thread[Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 6)];
        AtomicInteger next = new AtomicInteger();
        for (int t = 0; t < walkers.length; t++) {
            walkers[t] = new Thread(() -> {
                for (int i = next.getAndIncrement(); i < SEEDS; i = next.getAndIncrement()) {
                    try {
                        run(Rand.mix(4711, i));
                    } catch (RuntimeException e) {
                        check(false, "seed " + i + " threw " + e);
                    }
                }
            });
            walkers[t].start();
        }
        for (Thread walker : walkers) {
            walker.join();
        }
        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void frame() {
        check(Descent.restBottom(Descent.LAYERS - 1) - Descent.RIM >= Descent.MIN_Y, "the stack fits the dimension");
        check(Descent.MIN_Y % 16 == 0 && Descent.HEIGHT % 16 == 0, "the dimension is made of whole sections");
        check(Descent.slotAt(-1) == -1 && Descent.slotAt(0) == 0 && Descent.slotAt(Descent.WIDTH) == -1
                && Descent.slotAt(Descent.RUN_SPACING + 5) == 1, "which run a place belongs to");
        check(Descent.runSeed(5, 0) == 5 && Descent.runSeed(5, 1) != Descent.runSeed(5, 2), "every run has its own seed");
    }

    private static void sameSeedSameRun() {
        check(Arrays.equals(new RunPlan(1).column(3, 1), new RunPlan(1).column(3, 1)), "same seed, same blocks");
        check(!Arrays.equals(new RunPlan(1).column(3, 1), new RunPlan(2).column(3, 1)), "other seed, other blocks");
        check(new RunPlan(1).layer(0).spots().equals(new RunPlan(1).layer(0).spots()), "same seed, same spots");
    }

    private static void run(long seed) {
        String of = " (seed " + seed + ")";
        RunPlan plan = new RunPlan(seed);
        Grid grid = new Grid(plan);
        check(grid.fits(Descent.START_X, Descent.GROUND, Descent.START_Z)
                && grid.at(Descent.START_X, Descent.GROUND - 1, Descent.START_Z) != Mat.AIR, "standing at the start" + of);
        boolean[] seen = grid.reach(Descent.START_X, Descent.GROUND, Descent.START_Z);
        for (int i = 0; i < Descent.LAYERS; i++) {
            LayerPlan layer = plan.layer(i);
            RestRoom rest = plan.rest(i);
            String in = " in layer " + i + of;
            check(layer.portals().size() == 2, "two portals" + in);
            for (Spot p : layer.portals()) {
                check(seen[Grid.id(p.x(), p.y(), p.z())], "portal can be reached" + in);
                check(grid.at(p.x(), p.y() - 1, p.z()) == Mat.PORTAL, "portal is there" + in);
            }
            int lost = 0;
            int buried = 0;
            for (Spot s : layer.spots()) {
                lost += seen[Grid.id(s.x(), s.y(), s.z())] ? 0 : 1;
                buried += grid.at(s.x(), s.y() - 1, s.z()) == Mat.AIR ? 1 : 0;
            }
            check(lost == 0, lost + " spots can't be reached" + in);
            check(buried == 0, buried + " spots hang in the air" + in);
            check(layer.spots().stream().filter(s -> s.kind() == Spot.Kind.SMALL).count() >= 20, "enough enemies" + in);
            check(!seen[Grid.id(RestRoom.ARRIVE_X, rest.floor(), RestRoom.MID_Z)], "no way into the rest room but the portal" + in);
            // Through the portal.
            seen = grid.reach(RestRoom.ARRIVE_X, rest.floor(), RestRoom.MID_Z);
            check(seen[Grid.id(RestRoom.ALTAR_X, rest.floor(), RestRoom.MID_Z)], "altar can be reached" + in);
            check(!seen[Grid.id(layer.portals().getFirst().x(), layer.portals().getFirst().y(),
                    layer.portals().getFirst().z())], "no way back up" + in);
        }
        // Nothing opens to the outside.
        boolean closed = true;
        for (int y = Descent.MIN_Y; y < 0; y++) {
            for (int x = 0; x < Descent.WIDTH; x++) {
                closed &= grid.at(x, y, 0) == Mat.DENSE && grid.at(x, y, Descent.DEPTH - 1) == Mat.DENSE;
            }
        }
        check(closed, "the rim is whole" + of);
    }

    private static void cost() {
        long t = System.nanoTime();
        RunPlan plan = new RunPlan(99);
        double planMs = (System.nanoTime() - t) / 1e6;
        t = System.nanoTime();
        int n = 0;
        for (int cx = 0; cx < Descent.WIDTH / 16; cx++) {
            for (int cz = 0; cz < Descent.DEPTH / 16; cz++) {
                plan.column(cx, cz);
                n++;
            }
        }
        double each = (System.nanoTime() - t) / 1e6 / n;
        int small = 0;
        int staffs = 0;
        for (int i = 0; i < 40; i++) {
            LayerPlan l = new RunPlan(i).layer(0);
            small += (int) l.spots().stream().filter(s -> s.kind() == Spot.Kind.SMALL).count();
            staffs += (int) l.spots().stream().filter(s -> s.kind() == Spot.Kind.STAFF).count();
        }
        System.out.printf("plan %.1f ms, %d chunks at %.1f ms each; first layer on average: %.1f enemy spots, %.1f staffs%n",
                planMs, n, each, small / 40.0, staffs / 40.0);
        check(each < 60, "a chunk is worked out in " + each + " ms");
    }

    private WorldSelfTest() {
    }
}
