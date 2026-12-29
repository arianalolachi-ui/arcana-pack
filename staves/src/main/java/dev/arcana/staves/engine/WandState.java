package dev.arcana.staves.engine;

import java.util.List;

/**
 * Where a staff is in its spell row between shots. Immutable and tiny, so it can be saved on the
 * item stack.
 *
 * @param pos         how far this pass has come: the place of the next spell in the pass's order (0 = the start). For a
 *                    staff that doesn't shuffle that is its place in the row, see {@link Loadout#order}
 * @param rechargeAcc recharge-time changes collected from the spells drawn so far in this pass;
 *                    added to the staff's base recharge when the row runs out, then reset
 * @param seed        decides the order of this pass on a shuffle staff. The order follows from it, so the server and
 *                    the client's aim preview agree on it without the order itself being saved. 0 = none yet
 * @param alternate   whether the next "every other time" requirement of this staff is one that isn't met
 * @param skipped     row indices of spells still ahead that a requirement has set aside for the rest of this pass
 */
public record WandState(int pos, int rechargeAcc, long seed, boolean alternate, List<Integer> skipped) {

    public WandState {
        skipped = List.copyOf(skipped);
    }

    /** A staff at the start of its row with nothing collected. */
    public static final WandState START = new WandState(0, 0);

    public WandState(int pos, int rechargeAcc) {
        this(pos, rechargeAcc, 0L);
    }

    public WandState(int pos, int rechargeAcc, long seed) {
        this(pos, rechargeAcc, seed, false, List.of());
    }

    /** The seed of the pass after the one with this seed: a well-mixed other number, never 0. */
    public static long nextSeed(long seed) {
        long z = seed + 0x9E3779B97F4A7C15L; // SplitMix64
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return z == 0L ? 1L : z;
    }
}
