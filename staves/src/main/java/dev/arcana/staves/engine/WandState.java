package dev.arcana.staves.engine;

/**
 * Where a staff is in its spell row between shots. Immutable and tiny, so it can be saved on the
 * item stack.
 *
 * @param pos         index of the next spell to draw (0 = start of the row)
 * @param rechargeAcc recharge-time changes collected from the spells drawn so far in this pass;
 *                    added to the staff's base recharge when the row runs out, then reset
 */
public record WandState(int pos, int rechargeAcc) {

    /** A staff at the start of its row with nothing collected. */
    public static final WandState START = new WandState(0, 0);
}
