package dev.arcana.materials.sim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A tiny stand-in for the Minecraft world: solid everywhere except a hollow box, in sections loaded on request. */
final class FakeWorld implements MaterialSim.Source {
    private static final byte AIR = Material.AIR.id();
    private static final byte WALL = Material.WALL.id();

    final int x0;
    final int y0;
    final int z0;
    final int w;
    final int h;
    final int d;
    private final Map<Long, byte[]> sections = new HashMap<>();
    /** Sections reported as not loaded, by {@link MaterialSim#key}. */
    final Set<Long> missing = new HashSet<>();
    int loads;
    int writes;
    int needlessWrites;

    /** Air from (x0, y0, z0), {@code w} x {@code h} x {@code d} cells; walls around it. */
    FakeWorld(int x0, int y0, int z0, int w, int h, int d) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.w = w;
        this.h = h;
        this.d = d;
    }

    boolean inside(int x, int y, int z) {
        return x >= x0 && x < x0 + w && y >= y0 && y < y0 + h && z >= z0 && z < z0 + d;
    }

    private byte[] section(int sx, int sy, int sz) {
        return sections.computeIfAbsent(MaterialSim.key(sx, sy, sz), k -> {
            byte[] c = new byte[Section.CELLS];
            for (int i = 0; i < c.length; i++) {
                c[i] = inside(sx * 16 + (i & 15), sy * 16 + (i >> 8), sz * 16 + (i >> 4 & 15)) ? AIR : WALL;
            }
            return c;
        });
    }

    @Override
    public boolean load(int sx, int sy, int sz, byte[] out) {
        if (missing.contains(MaterialSim.key(sx, sy, sz))) {
            return false;
        }
        loads++;
        System.arraycopy(section(sx, sy, sz), 0, out, 0, Section.CELLS);
        return true;
    }

    byte get(int x, int y, int z) {
        return section(x >> 4, y >> 4, z >> 4)[Section.index(x & 15, y & 15, z & 15)];
    }

    void set(int x, int y, int z, Material m) {
        put(x, y, z, m.id());
    }

    /** A cell as {@link Cells} makes them. */
    void put(int x, int y, int z, byte cell) {
        section(x >> 4, y >> 4, z >> 4)[Section.index(x & 15, y & 15, z & 15)] = cell;
    }

    /** Fills a box given relative to the hollow's corner. */
    void fill(int x, int y, int z, int w, int h, int d, Material m) {
        for (int a = 0; a < w; a++) {
            for (int b = 0; b < h; b++) {
                for (int c = 0; c < d; c++) {
                    set(x0 + x + a, y0 + y + b, z0 + z + c, m);
                }
            }
        }
    }

    /** Cells with any of a material in them. */
    int count(Material m) {
        int n = 0;
        for (byte[] c : sections.values()) {
            for (byte cell : c) {
                if (Cells.material(cell) == m) {
                    n++;
                }
            }
        }
        return n;
    }

    /** How much of a material there is, in blocks: a liquid's cells may be part full. */
    double amount(Material m) {
        int n = 0;
        for (byte[] c : sections.values()) {
            for (byte cell : c) {
                if (Cells.material(cell) == m) {
                    n += Cells.amount(cell);
                }
            }
        }
        return n / (double) Cells.FULL;
    }

    /** Wakes every section the hollow touches. */
    void wakeAll(MaterialSim sim) {
        for (int sy = y0 >> 4; sy <= y0 + h - 1 >> 4; sy++) {
            for (int sz = z0 >> 4; sz <= z0 + d - 1 >> 4; sz++) {
                for (int sx = x0 >> 4; sx <= x0 + w - 1 >> 4; sx++) {
                    sim.reload(sx, sy, sz);
                }
            }
        }
    }

    /** Copies the simulation's changes into this world, like the Minecraft side does. Returns cells written. */
    int sync(MaterialSim sim) {
        int n = 0;
        for (Section s : sim.changedSections()) {
            byte[] c = section(s.sx, s.sy, s.sz);
            long[] bits = s.changedBits();
            for (int i = 0; i < Section.CELLS; i++) {
                if ((bits[i >> 6] >>> i & 1L) != 0) {
                    if (c[i] == s.cell(i)) {
                        needlessWrites++;
                    } else {
                        c[i] = s.cell(i);
                        n++;
                    }
                }
            }
        }
        sim.clearChanged();
        writes += n;
        return n;
    }
}
