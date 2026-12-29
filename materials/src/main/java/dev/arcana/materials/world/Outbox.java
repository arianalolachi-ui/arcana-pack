package dev.arcana.materials.world;

import dev.arcana.materials.sim.Section;
import it.unimi.dsi.fastutil.shorts.AbstractShortSet;
import it.unimi.dsi.fastutil.shorts.ShortIterator;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Arrays;
import java.util.NoSuchElementException;

/** Cells of one chunk section that were written to the world but not sent to players yet. */
final class Outbox {
    final int sx;
    final int sy;
    final int sz;
    private final long[] cells = new long[Section.CELLS / 64];
    private int count;
    /** Far in the past, so the first change goes out at once. */
    private long sentAt = Long.MIN_VALUE / 2;
    /** Columns (16 rows of 16 bits) whose heightmap entries are out of date. */
    private final short[] columns = new short[16];
    private boolean columnsChanged;

    Outbox(int sx, int sy, int sz) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
    }

    /** @param i cell index as in {@link Section#index} */
    void add(int i) {
        long bit = 1L << i;
        if ((cells[i >> 6] & bit) == 0) {
            cells[i >> 6] |= bit;
            count++;
        }
        columns[i >> 4 & 15] |= (short) (1 << (i & 15));
        columnsChanged = true;
    }

    int count() {
        return count;
    }

    boolean due(long now, int every) {
        return count > 0 && now - sentAt >= every;
    }

    void sent(long now) {
        Arrays.fill(cells, 0L);
        count = 0;
        sentAt = now;
    }

    boolean columnsChanged() {
        return columnsChanged;
    }

    boolean columnChanged(int x, int z) {
        return (columns[z] >> x & 1) != 0;
    }

    void columnsDone() {
        Arrays.fill(columns, (short) 0);
        columnsChanged = false;
    }

    /** The waiting cells in the packed form vanilla's section packet reads them in ({@code x << 8 | z << 4 | y}). */
    Positions positions() {
        return new Positions();
    }

    /**
     * A read-only view, in place of filling a hash set with thousands of entries per packet. The packet only asks for
     * {@code size()} and iterates once, reading the blocks from the {@link LevelChunkSection}.
     */
    final class Positions extends AbstractShortSet {
        @Override
        public int size() {
            return count;
        }

        @Override
        public ShortIterator iterator() {
            return new ShortIterator() {
                private int word = -1;
                private long bits;

                @Override
                public boolean hasNext() {
                    while (bits == 0) {
                        if (++word >= cells.length) {
                            word = cells.length;
                            return false;
                        }
                        bits = cells[word];
                    }
                    return true;
                }

                @Override
                public short nextShort() {
                    if (!hasNext()) {
                        throw new NoSuchElementException();
                    }
                    int i = word << 6 | Long.numberOfTrailingZeros(bits);
                    bits &= bits - 1;
                    return (short) ((i & 15) << 8 | (i >> 4 & 15) << 4 | i >> 8);
                }
            };
        }
    }
}
