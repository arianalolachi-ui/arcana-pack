package dev.arcana.materials.sim;

/**
 * What one byte of the grid means: a {@link Material}, and for liquids how full the cell is, in eighths. A full cell
 * is just the material's own id, so everything that isn't a liquid, and every full block of one, is simply that.
 */
public final class Cells {
    /** A full cell. */
    public static final int FULL = 8;

    private static final Material[] ALL = Material.values();
    /** First code of a liquid's part-filled cells, by material id; 0 for what isn't a liquid. */
    private static final int[] FIRST = new int[ALL.length];
    /** How many codes there are. They fit a byte, read without a sign. */
    static final int COUNT;
    private static final Material[] MATERIAL;
    private static final int[] AMOUNT;

    static {
        int count = ALL.length;
        for (Material m : ALL) {
            if (m.kind() == Material.Kind.LIQUID) {
                FIRST[m.id()] = count;
                count += FULL - 1;
            }
        }
        if (count > 256) {
            throw new IllegalStateException("too many liquids for one byte a cell: " + count);
        }
        COUNT = count;
        MATERIAL = new Material[count];
        AMOUNT = new int[count];
        for (Material m : ALL) {
            MATERIAL[m.id()] = m;
            AMOUNT[m.id()] = FULL;
            for (int a = 1; a < FULL && FIRST[m.id()] > 0; a++) {
                MATERIAL[FIRST[m.id()] + a - 1] = m;
                AMOUNT[FIRST[m.id()] + a - 1] = a;
            }
        }
    }

    private Cells() {
    }

    /** The cell for {@code amount} eighths of a material; whatever isn't a liquid only comes in full blocks. */
    public static byte of(Material m, int amount) {
        return (byte) code(m.id(), amount);
    }

    static int code(int material, int amount) {
        return amount <= 0 ? Material.AIR.id()
                : amount >= FULL || FIRST[material] == 0 ? material : FIRST[material] + amount - 1;
    }

    public static Material material(byte cell) {
        return MATERIAL[cell & 255];
    }

    /** How full it is, from 1 to {@link #FULL}. */
    public static int amount(byte cell) {
        return AMOUNT[cell & 255];
    }
}
