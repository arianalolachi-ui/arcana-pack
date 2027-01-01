package dev.arcana.materials.sim;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * One discharge of electricity on its way through whatever conducts. It goes from cell to neighbouring cell, never into
 * the same one twice, until its energy is spent (one for each cell) or there is nowhere left to go. Mostly it goes on from
 * where it got to last, so it runs in threads; now and then it branches off from somewhere behind. So a wire carries it far,
 * and in a wide pool it stays around where it went in.
 */
public final class Current {
    /** The most energy one can have: keeps its cells, and with them its memory, bounded. */
    public static final int MOST_ENERGY = 1000;
    /** One step in this many starts from an older cell. */
    private static final int BRANCHES = 5;
    /** Coordinates are kept relative to the start, this many bits each. */
    private static final int BITS = 12;
    private static final int MIDDLE = 1 << BITS - 1;
    private static final int MASK = (1 << BITS) - 1;
    private static final long NONE = -1L;

    /** Whether the cell there carries electricity. */
    @FunctionalInterface
    public interface Wire {
        boolean conducts(int x, int y, int z);
    }

    /** Hears of every cell it gets to, and of the one it came from. */
    @FunctionalInterface
    public interface Path {
        void reached(int x, int y, int z, int fromX, int fromY, int fromZ);
    }

    private final int x0;
    private final int y0;
    private final int z0;
    private final SplittableRandom random;
    private int energy;
    /** Cells next to where it has been, each with the way back in the bits above its place. */
    private long[] open = new long[64];
    private int opened;
    /** Every place that has been looked at: open addressing, never more than half full. */
    private long[] seen = new long[256];
    private int seenCount;

    public Current(int x, int y, int z, int energy, long seed) {
        this.x0 = x;
        this.y0 = y;
        this.z0 = z;
        this.energy = Math.min(energy, MOST_ENERGY);
        this.random = new SplittableRandom(seed);
        Arrays.fill(seen, NONE);
        long start = pack(0, 0, 0);
        see(start);
        push(start, 6);
    }

    public boolean isOver() {
        return energy <= 0 || opened == 0;
    }

    /** Goes on for at most this many cells. Returns how many it was. */
    public int run(int cells, Wire wire, Path path) {
        int done = 0;
        while (done < cells && !isOver()) {
            int at = random.nextInt(BRANCHES) == 0 ? random.nextInt(opened) : opened - 1;
            long next = open[at];
            // The rest keep their order, or the newest would not be the last one.
            System.arraycopy(open, at + 1, open, at, opened - at - 1);
            opened--;
            int x = (int) (next & MASK) - MIDDLE;
            int y = (int) (next >> BITS & MASK) - MIDDLE;
            int z = (int) (next >> 2 * BITS & MASK) - MIDDLE;
            // It may have flowed off since.
            if (!wire.conducts(x0 + x, y0 + y, z0 + z)) {
                continue;
            }
            int back = (int) (next >> 3 * BITS);
            path.reached(x0 + x, y0 + y, z0 + z, x0 + x + dx(back), y0 + y + dy(back), z0 + z + dz(back));
            energy--;
            done++;
            int first = random.nextInt(6);
            for (int i = 0; i < 6; i++) {
                int way = (first + i) % 6;
                int nx = x + dx(way);
                int ny = y + dy(way);
                int nz = z + dz(way);
                long there = pack(nx, ny, nz);
                if (see(there) && wire.conducts(x0 + nx, y0 + ny, z0 + nz)) {
                    push(there, way ^ 1);
                }
            }
        }
        return done;
    }

    /** Ways come in pairs, so the last bit turns one round. 6 is nowhere. */
    private static int dx(int way) {
        return way == 0 ? 1 : way == 1 ? -1 : 0;
    }

    private static int dy(int way) {
        return way == 2 ? 1 : way == 3 ? -1 : 0;
    }

    private static int dz(int way) {
        return way == 4 ? 1 : way == 5 ? -1 : 0;
    }

    private static long pack(int x, int y, int z) {
        return x + MIDDLE | (long) (y + MIDDLE) << BITS | (long) (z + MIDDLE) << 2 * BITS;
    }

    private void push(long place, int back) {
        if (opened == open.length) {
            open = Arrays.copyOf(open, opened * 2);
        }
        open[opened++] = place | (long) back << 3 * BITS;
    }

    /** Returns false if it has been looked at before. */
    private boolean see(long place) {
        if (seenCount * 2 >= seen.length) {
            long[] old = seen;
            seen = new long[old.length * 2];
            Arrays.fill(seen, NONE);
            for (long p : old) {
                if (p != NONE) {
                    seen[slot(p)] = p;
                }
            }
        }
        int slot = slot(place);
        if (seen[slot] == place) {
            return false;
        }
        seen[slot] = place;
        seenCount++;
        return true;
    }

    private int slot(long place) {
        long h = place * 0x9E3779B97F4A7C15L;
        int slot = (int) (h ^ h >>> 32) & seen.length - 1;
        while (seen[slot] != NONE && seen[slot] != place) {
            slot = slot + 1 & seen.length - 1;
        }
        return slot;
    }
}
