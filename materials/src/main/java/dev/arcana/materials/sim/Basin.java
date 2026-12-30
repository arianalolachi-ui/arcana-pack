package dev.arcana.materials.sim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds where a liquid would come to rest if it were poured out at a place: it runs down to the lowest ground nearby and
 * fills the hollow there, layer by layer, so a pool can be put down lying still. Pure Java, so any mod's own map will do.
 */
public final class Basin {
    /** How far down liquid falls, and how often it finds a lower place next to where it landed. */
    private static final int MAX_FALL = 48;
    private static final int MAX_STEPS_DOWN = 32;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public enum Cell {
        FREE, SOLID,
        /** Not ours to fill, such as a chunk that isn't there: a hollow that reaches this counts as open. */
        AWAY
    }

    @FunctionalInterface
    public interface Space {
        Cell at(int x, int y, int z);
    }

    private Basin() {
    }

    /**
     * @param cells the most blocks it may use. What isn't enough for a full layer makes a shallower one on top, so a
     *              pool's surface is always flat
     * @param reach how far from the start it may spread, sideways
     * @return the cells to fill as {x, y, z, eighths}, from the bottom up; empty if nothing would stay
     */
    public static List<int[]> fill(Space space, int x, int y, int z, int cells, int reach) {
        int left = cells * Cells.FULL;
        List<int[]> filled = new ArrayList<>();
        if (space.at(x, y, z) != Cell.FREE) {
            return filled;
        }
        int[] start = {x, y, z};
        List<int[]> layer = null;
        for (int n = 0; n < MAX_STEPS_DOWN; n++) {
            start = land(space, start);
            if (start == null) {
                return filled;
            }
            int[][] lower = new int[1][];
            layer = layer(space, List.of(start), Set.of(), left, x, z, reach, lower);
            if (lower[0] == null) {
                break;
            }
            start = lower[0]; // it runs on, down there
            layer = null;
        }
        Set<Long> below = new HashSet<>();
        while (layer != null && !layer.isEmpty()) {
            int deep = Math.min(Cells.FULL, left / layer.size());
            for (int[] c : layer) {
                filled.add(new int[]{c[0], c[1], c[2], deep});
            }
            left -= deep * layer.size();
            if (deep < Cells.FULL || left == 0) {
                break;
            }
            below.clear();
            List<int[]> above = new ArrayList<>();
            for (int[] c : layer) {
                below.add(key(c[0], c[2]));
                if (space.at(c[0], c[1] + 1, c[2]) == Cell.FREE) {
                    above.add(new int[]{c[0], c[1] + 1, c[2]});
                }
            }
            layer = above.isEmpty() ? null
                    : layer(space, above, below, left, x, z, reach, new int[1][]);
        }
        return filled;
    }

    /** Straight down to the ground, or null if there is none. */
    private static int[] land(Space space, int[] from) {
        for (int y = from[1]; y > from[1] - MAX_FALL; y--) {
            Cell under = space.at(from[0], y - 1, from[2]);
            if (under == Cell.SOLID) {
                return new int[]{from[0], y, from[2]};
            } else if (under == Cell.AWAY) {
                return null;
            }
        }
        return null;
    }

    /**
     * Everything one layer of liquid would cover, or null if it can't stay: too much, too far, or it would run off. In
     * the last case {@code lower} gets the first place where it would.
     */
    private static List<int[]> layer(Space space, List<int[]> from, Set<Long> below, int most, int x0, int z0, int reach,
                                     int[][] lower) {
        int y = from.get(0)[1];
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        List<int[]> out = new ArrayList<>();
        for (int[] c : from) {
            if (seen.add(key(c[0], c[2]))) {
                open.add(c);
            }
        }
        while (!open.isEmpty()) {
            int[] c = open.remove();
            if (!below.contains(key(c[0], c[2]))) {
                Cell under = space.at(c[0], y - 1, c[2]);
                if (under == Cell.FREE) {
                    lower[0] = new int[]{c[0], y - 1, c[2]};
                }
                if (under != Cell.SOLID) {
                    return null;
                }
            }
            out.add(c);
            if (out.size() > most) {
                return null;
            }
            for (int[] side : SIDES) {
                int x = c[0] + side[0];
                int z = c[2] + side[1];
                Cell cell = space.at(x, y, z);
                if (cell == Cell.SOLID || !seen.add(key(x, z))) {
                    continue;
                }
                if (cell == Cell.AWAY || Math.max(Math.abs(x - x0), Math.abs(z - z0)) > reach) {
                    return null;
                }
                open.add(new int[]{x, y, z});
            }
        }
        return out;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
