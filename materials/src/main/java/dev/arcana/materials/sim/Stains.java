package dev.arcana.materials.sim;

import java.util.Arrays;
import java.util.List;

/**
 * How much of a creature each {@link Stain} covers, 0 to 1. As in Noita, a stain only does something from a certain
 * cover on, liquids wash each other off, stains drop off by themselves (much faster on the move), and fire dries them.
 * How fast all that goes is our own guess: Noita decides it in its compiled engine.
 *
 * <p>Packs into a few longs, 9 bits a stain and 7 stains in each, which is what gets saved and sent to clients.
 */
public final class Stains {
    /** A stain counts from this cover on. */
    public static final double SHOWS = 0.2;

    /** Seconds under the surface until a stain covers everything. */
    private static final double SOAK_SECONDS = 1.0;
    /** Standing in a pool up to the hips splashes higher than the hips. */
    private static final double SPLASH = 1.5;
    /** Seconds for a full stain to drop off, standing still and moving. */
    private static final double DRY_STILL = 45.0;
    private static final double DRY_MOVING = 15.0;
    /** Seconds fire takes to dry a full stain, and to burn off a coat of oil. */
    private static final double FIRE_DRIES = 3.0;
    private static final double OIL_BURNS = 6.0;
    private static final double SPIRITS_BURN = 1.5;

    private static final int BITS = 9;
    private static final int FULL = (1 << BITS) - 1;
    private static final Stain[] ALL = Stain.values();
    private static final int IN_ONE = 63 / BITS;
    /** What {@link #pack} gives for someone clean. */
    public static final List<Long> CLEAN = List.of();

    private final double[] cover = new double[ALL.length];

    public static Stains unpack(List<Long> packed) {
        Stains s = new Stains();
        for (int i = 0; i < ALL.length && i / IN_ONE < packed.size(); i++) {
            s.cover[i] = (packed.get(i / IN_ONE) >>> i % IN_ONE * BITS & FULL) / (double) FULL;
        }
        return s;
    }

    /** As short as it can be: nothing at all if clean. */
    public List<Long> pack() {
        long[] packed = new long[(ALL.length + IN_ONE - 1) / IN_ONE];
        int used = 0;
        for (int i = 0; i < ALL.length; i++) {
            long some = Math.round(cover[i] * FULL);
            if (some > 0) {
                packed[i / IN_ONE] |= some << i % IN_ONE * BITS;
                used = i / IN_ONE + 1;
            }
        }
        if (used == 0) {
            return CLEAN;
        }
        Long[] out = new Long[used];
        for (int i = 0; i < used; i++) {
            out[i] = packed[i];
        }
        return List.of(out);
    }

    /** Whether there is nothing at all, not even too little to count. */
    public boolean isClean() {
        for (double c : cover) {
            if (c > 0) {
                return false;
            }
        }
        return true;
    }

    public double cover(Stain s) {
        return cover[s.ordinal()];
    }

    /** Whether there is enough of it to do something. */
    public boolean has(Stain s) {
        return cover[s.ordinal()] >= SHOWS;
    }

    /** Whether any stain at all does something: what a perk for the clean asks. */
    public boolean any() {
        for (Stain s : ALL) {
            if (has(s)) {
                return true;
            }
        }
        return false;
    }

    public boolean stopsFire() {
        for (Stain s : ALL) {
            if (s.stopsFire() && has(s)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Time in a liquid. It covers up to a bit more than the part of the body that is in it, and washes off the others.
     *
     * @param share how much of the body is in it, 0 to 1
     */
    public void soak(Stain in, double share, double seconds) {
        double gain = Math.min(1.0, share * SPLASH) * seconds / SOAK_SECONDS;
        for (Stain s : ALL) {
            int i = s.ordinal();
            if (s == in) {
                cover[i] = Math.max(cover[i], Math.min(Math.min(1.0, share * SPLASH), cover[i] + gain));
            } else {
                cover[i] = Math.max(0.0, cover[i] - gain);
            }
        }
    }

    /** Splashes a creature: blood from a wound, a broken flask. Washes nothing off. */
    public void splash(Stain with, double amount) {
        cover[with.ordinal()] = Math.min(1.0, cover[with.ordinal()] + amount);
    }

    /** @param rate how fast stains drop off, 1 normally */
    public void dry(double seconds, boolean moving, double rate) {
        double by = seconds * rate / (moving ? DRY_MOVING : DRY_STILL);
        for (Stain s : ALL) {
            cover[s.ordinal()] = Math.max(0.0, cover[s.ordinal()] - by * s.dries());
        }
    }

    /** Time in or near fire: dries everything but oil and a charm. */
    public void heat(double seconds) {
        for (Stain s : ALL) {
            if (s != Stain.OILY && s != Stain.CHARMED) {
                cover[s.ordinal()] = Math.max(0.0, cover[s.ordinal()] - seconds / FIRE_DRIES);
            }
        }
    }

    /** Time on fire: oil burns away, spirits in no time. */
    public void burnOff(double seconds) {
        cover[Stain.OILY.ordinal()] = Math.max(0.0, cover[Stain.OILY.ordinal()] - seconds / OIL_BURNS);
        cover[Stain.TIPSY.ordinal()] = Math.max(0.0, cover[Stain.TIPSY.ordinal()] - seconds / SPIRITS_BURN);
    }

    public void clear() {
        Arrays.fill(cover, 0.0);
    }
}
