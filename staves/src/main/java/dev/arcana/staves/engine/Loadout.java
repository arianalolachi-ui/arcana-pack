package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * One staff as the engine sees it: its stats and the spells on it.
 *
 * @param stats      the staff's numbers
 * @param row        the spells in its filled slots, in slot order. "Row index" means a place in this list
 * @param alwaysCast spells that are part of the staff itself: every shot casts them, for free, and they are not in the
 *                   row (see {@link Shot})
 */
public record Loadout(StaffStats stats, List<SpellDef> row, List<SpellDef> alwaysCast) {

    public Loadout {
        row = List.copyOf(row);
        alwaysCast = List.copyOf(alwaysCast);
    }

    public Loadout(StaffStats stats, List<SpellDef> row) {
        this(stats, row, List.of());
    }

    /** Whether pulling the trigger can do anything at all. */
    public boolean canFire() {
        return !row.isEmpty() || !alwaysCast.isEmpty();
    }

    /**
     * The order this pass draws the row in, as row indices: slot order, or for a shuffle staff a random one that its
     * seed decides. Noita shuffles when it recharges, so one pass keeps its order.
     */
    public List<Integer> order(WandState state) {
        List<Integer> order = new ArrayList<>(row.size());
        for (int i = 0; i < row.size(); i++) {
            order.add(i);
        }
        if (stats.shuffle()) {
            shuffle(order, state.seed());
        }
        return order;
    }

    /** Every order is equally likely. Spelled out by {@link Random}'s contract, so all machines agree. */
    static void shuffle(List<Integer> slots, long seed) {
        Collections.sort(slots);
        Collections.shuffle(slots, new Random(seed));
    }

    /** Row index of the spell the next shot draws first, or -1 if there is none. */
    public int next(WandState state) {
        if (row.isEmpty()) {
            return -1;
        }
        List<Integer> order = order(state);
        return order.get(state.pos() >= 0 && state.pos() < order.size() ? state.pos() : 0);
    }
}
