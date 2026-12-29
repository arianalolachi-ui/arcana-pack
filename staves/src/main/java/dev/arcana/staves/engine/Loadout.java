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
 * @param uses       uses left for each spell of the row, {@link SpellDef#UNLIMITED} where they don't run out
 */
public record Loadout(StaffStats stats, List<SpellDef> row, List<SpellDef> alwaysCast, List<Integer> uses) {

    public Loadout {
        row = List.copyOf(row);
        alwaysCast = List.copyOf(alwaysCast);
        uses = List.copyOf(uses);
        if (uses.size() != row.size()) {
            throw new IllegalArgumentException(row.size() + " spells but uses for " + uses.size());
        }
    }

    /** With every limited spell full. */
    public Loadout(StaffStats stats, List<SpellDef> row, List<SpellDef> alwaysCast) {
        this(stats, row, alwaysCast, row.stream().map(SpellDef::maxUses).toList());
    }

    public Loadout(StaffStats stats, List<SpellDef> row) {
        this(stats, row, List.of());
    }

    /** The staff for a caster whose limited spells don't run out ({@link ShotRules#unlimitedUses}). */
    public Loadout unlimited() {
        List<Integer> endless = new ArrayList<>(uses);
        for (int i = 0; i < row.size(); i++) {
            if (!row.get(i).staysLimited()) {
                endless.set(i, SpellDef.UNLIMITED);
            }
        }
        return new Loadout(stats, row, alwaysCast, endless);
    }

    /** Whether there is a spell on the staff at all, spent or not. */
    public boolean hasSpells() {
        return !row.isEmpty() || !alwaysCast.isEmpty();
    }

    /** Whether pulling the trigger can do anything. */
    public boolean canFire() {
        return !alwaysCast.isEmpty() || uses.stream().anyMatch(n -> n != 0);
    }

    /** Whether this spell of the row has no uses left. It is then as good as an empty slot. */
    public boolean spent(int rowIndex) {
        return uses.get(rowIndex) == 0;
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
        List<Integer> order = order(state);
        int from = state.pos() >= 0 && state.pos() < order.size() ? state.pos() : 0;
        for (int i = 0; i < order.size(); i++) {
            int slot = order.get((from + i) % order.size());
            if (!spent(slot)) {
                return slot;
            }
        }
        return -1;
    }
}
