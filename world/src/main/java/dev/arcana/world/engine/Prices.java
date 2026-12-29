package dev.arcana.world.engine;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellDepth;

import java.util.function.Predicate;

/**
 * What things cost and how early they turn up. The shape is Noita's (a spell costs part of its own worth plus something
 * that grows with the square of the depth, a staff a base plus something that grows ever faster); the numbers are ours.
 */
public final class Prices {

    private Prices() {
    }

    /** @param depth 1 for the first rest room */
    static int spell(SpellDef def, int depth) {
        return tens(0.6 * SpellDepth.worth(def) + 12 * depth * depth);
    }

    static int staff(Rand r, int depth) {
        return tens((110 + 80 * (depth + depth * depth) / 2.0) * r.between(0.85, 1.15));
    }

    static int tens(double gold) {
        return (int) Math.max(10, Math.round(gold / 10) * 10);
    }

    /** A random spell of some sort; ones that belong deeper come up now and then. */
    static SpellDef pick(Rand r, int level, Predicate<SpellDef> which) {
        return SpellDepth.pick(r::next, level, which);
    }
}
