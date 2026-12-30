package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A change to a staff's row, worked out in full before anything moves. As in Noita every spell is one thing that is in
 * one place: on the staff or among the loose spells its owner carries. It keeps the uses it has left wherever it goes.
 *
 * @param row      the new row, slot by slot
 * @param taken    places among the loose spells that give theirs away
 * @param returned spells that leave the staff and need a place among the loose ones
 */
public record RowChange(List<Spell> row, Set<Integer> taken, List<Spell> returned) {

    /** Where a spell of the new row comes from: nowhere, it is a new one. Only for those who get their spells for free. */
    public static final int FRESH = -1;
    /** From this number on it is a place among the loose spells; below, a slot of the staff. */
    public static final int LOOSE = 100;

    /**
     * One spell.
     *
     * @param id   "" for an empty slot
     * @param uses uses left, or {@link SpellDef#UNLIMITED}
     */
    public record Spell(String id, int uses) {
        public static final Spell NONE = new Spell("", SpellDef.UNLIMITED);

        public static Spell fresh(SpellDef def) {
            return new Spell(def.id(), def.maxUses());
        }

        public boolean isNone() {
            return id.isEmpty();
        }
    }

    /**
     * What this change does, if it is allowed.
     *
     * @param old      the staff's row as it is
     * @param loose    the loose spells by their place
     * @param ids      the row somebody asks for, "" for an empty slot
     * @param from     for each slot of it, where its spell comes from
     * @param capacity slots of the staff
     * @param free     spells cost nothing: one that isn't where it is said to be is a new one, and one that leaves the
     *                 staff is gone
     * @return null if it is not allowed: a spell that isn't where it is said to be, or is asked for twice
     */
    public static RowChange of(List<Spell> old, Map<Integer, Spell> loose, List<String> ids, List<Integer> from,
                               int capacity, boolean free) {
        List<Spell> row = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < Math.min(capacity, ids.size()); i++) {
            SpellDef def = Spells.get(ids.get(i));
            if (def == null) {
                row.add(Spell.NONE);
                continue;
            }
            int source = i < from.size() ? from.get(i) : FRESH;
            Spell there = source >= LOOSE ? free ? null : loose.get(source - LOOSE)
                    : source >= 0 && source < old.size() ? old.get(source) : null;
            boolean found = there != null && there.id().equals(def.id()) && used.add(source);
            if (!found && !free) {
                return null;
            }
            row.add(found ? there : Spell.fresh(def));
        }
        while (!row.isEmpty() && row.getLast().isNone()) {
            row.removeLast();
        }
        Set<Integer> taken = new HashSet<>();
        used.stream().filter(s -> s >= LOOSE).forEach(s -> taken.add(s - LOOSE));
        List<Spell> returned = new ArrayList<>();
        for (int i = 0; i < old.size() && !free; i++) {
            if (!old.get(i).isNone() && !used.contains(i)) {
                returned.add(old.get(i));
            }
        }
        return new RowChange(List.copyOf(row), Set.copyOf(taken), List.copyOf(returned));
    }
}
