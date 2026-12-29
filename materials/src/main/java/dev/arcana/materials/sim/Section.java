package dev.arcana.materials.sim;

import java.util.Arrays;

/**
 * One 16x16x16 piece of the material grid: a byte per cell, the cells changed since the last {@link #clearChanged()},
 * and a dirty box per update rate around the cells that may still move.
 */
public final class Section {
    public static final int CELLS = 4096;
    /** Update-rate classes: every step, every 2nd, every 4th. */
    static final int CLASSES = 3;

    public final int sx;
    public final int sy;
    public final int sz;
    final long key;
    final byte[] cells = new byte[CELLS];

    /** The cells as the world has them, copied when the first one changes after {@link #clearChanged()}. */
    private final byte[] inWorld = new byte[CELLS];
    private boolean tracking;
    private final long[] changed = new long[CELLS / 64];
    private int changedCount;

    private final long[] moved = new long[CELLS / 64];
    private int movedStep = -1;

    /** The 27 sections around this one (itself in the middle), filled in on first use. */
    final Section[] near = new Section[27];
    final Box[] box = {new Box(), new Box(), new Box()};
    /** What is left of an update that ran out of budget halfway. */
    final Box rest = new Box();
    final int[] count = new int[CLASSES];

    boolean listedAwake;
    boolean listedChanged;
    int lastUsedStep;

    Section(int sx, int sy, int sz, long key) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.key = key;
    }

    public static int index(int x, int y, int z) {
        return y << 8 | z << 4 | x;
    }

    public byte cell(int index) {
        return cells[index];
    }

    /** One bit per cell index that differs from the world, as of the last {@link #clearChanged()}. */
    public long[] changedBits() {
        return changed;
    }

    public int changedCount() {
        return changedCount;
    }

    void clearChanged() {
        if (changedCount > 0) {
            Arrays.fill(changed, 0L);
            changedCount = 0;
        }
        tracking = false;
    }

    /** Call before the first change to {@link #cells} since {@link #clearChanged()}. */
    void trackChanges() {
        if (!tracking) {
            System.arraycopy(cells, 0, inWorld, 0, CELLS);
            tracking = true;
        }
    }

    /**
     * Notes that a cell now holds {@code id}. Returns how the number of cells that differ from the world changed:
     * 1, 0, or -1 when the cell is back to what the world has (the inside of a falling column, for example).
     */
    int markChanged(int i, byte id) {
        long bit = 1L << i;
        boolean was = (changed[i >> 6] & bit) != 0;
        boolean is = inWorld[i] != id;
        if (was == is) {
            return 0;
        }
        changed[i >> 6] ^= bit;
        int by = is ? 1 : -1;
        changedCount += by;
        return by;
    }

    boolean movedIn(int step, int i) {
        return movedStep == step && (moved[i >> 6] >>> i & 1L) != 0;
    }

    void markMoved(int step, int i) {
        if (movedStep != step) {
            Arrays.fill(moved, 0L);
            movedStep = step;
        }
        moved[i >> 6] |= 1L << i;
    }

    int materialCells() {
        return count[0] + count[1] + count[2];
    }

    boolean hasWork() {
        if (!rest.isEmpty()) {
            return true;
        }
        for (int c = 0; c < CLASSES; c++) {
            if (count[c] > 0 && !box[c].isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** An axis-aligned box of cells, both ends included. Empty when {@code minY > maxY}. */
    static final class Box {
        int minX;
        int minY;
        int minZ;
        int maxX;
        int maxY;
        int maxZ;

        Box() {
            clear();
        }

        void clear() {
            minX = minY = minZ = 16;
            maxX = maxY = maxZ = -1;
        }

        boolean isEmpty() {
            return minY > maxY;
        }

        void include(int x0, int y0, int z0, int x1, int y1, int z1) {
            minX = Math.min(minX, x0);
            minY = Math.min(minY, y0);
            minZ = Math.min(minZ, z0);
            maxX = Math.max(maxX, x1);
            maxY = Math.max(maxY, y1);
            maxZ = Math.max(maxZ, z1);
        }

        void include(Box o) {
            if (!o.isEmpty()) {
                include(o.minX, o.minY, o.minZ, o.maxX, o.maxY, o.maxZ);
            }
        }
    }
}
