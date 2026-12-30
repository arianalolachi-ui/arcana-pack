package dev.arcana.perks.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The shuffled list of perks a run offers, always the same for the same seed. The rules follow Noita's (read from its
 * scripts, rewritten; docs/DESIGN.md section 9):
 * <ul>
 *   <li>a perk that doesn't stack is in the list once, and one with no {@link Perk#listCopies()} never;</li>
 *   <li>one that stacks is in it a random number of times, up to {@link Perk#listCopies()}, low numbers being
 *       likelier;</li>
 *   <li>after shuffling, a copy that has the same perk within the {@link #MIN_GAP} places before it is taken out. This
 *       goes once through the list, from the back, so what is taken out further forward can still bring two copies
 *       a little closer together.</li>
 * </ul>
 */
final class OfferList {

    /** How many places before a copy are checked for the same perk. */
    static final int MIN_GAP = 4;

    private OfferList() {
    }

    static List<Perk> build(long seed, Collection<Perk> perks) {
        Random random = new Random(seed ^ 0x5DEECE66DL * 31);
        List<Perk> list = new ArrayList<>();
        for (Perk p : perks) {
            if (p.listCopies() == 0) {
                continue;
            }
            // Two rolls, as in Noita: first the ceiling, then the number.
            int copies = p.stacks() ? 1 + random.nextInt(1 + random.nextInt(p.listCopies())) : 1;
            for (int i = 0; i < copies; i++) {
                list.add(p);
            }
        }
        Collections.shuffle(list, random);
        thin(list);
        return List.copyOf(list);
    }

    /** Takes out copies that are too close behind another one. */
    static <T> void thin(List<T> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            if (list.subList(Math.max(0, i - MIN_GAP), i).contains(list.get(i))) {
                list.remove(i);
            }
        }
    }
}
