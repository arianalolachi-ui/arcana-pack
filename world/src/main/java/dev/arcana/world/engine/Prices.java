package dev.arcana.world.engine;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;

import java.util.List;
import java.util.function.Predicate;

/**
 * What things cost and how early they turn up. The shape is Noita's (a spell costs part of its own worth plus something
 * that grows with the square of the depth, a staff a base plus something that grows ever faster); the numbers are ours.
 */
public final class Prices {

    private Prices() {
    }

    /** Worth of a spell, going by its mana, its kind and whether it runs out. */
    static int worth(SpellDef def) {
        double kind = switch (def.kind()) {
            case PROJECTILE -> 60;
            case MODIFIER -> 80;
            default -> 70;
        };
        return (int) (kind + 4 * Math.abs(def.manaCost()) + (def.limited() ? 40 : 0) + (def.draw() > 0 ? 10 * def.draw() : 0));
    }

    /** @param depth 1 for the first rest room */
    static int spell(SpellDef def, int depth) {
        return tens(0.6 * worth(def) + 12 * depth * depth);
    }

    static int staff(Rand r, int depth) {
        return tens((110 + 80 * (depth + depth * depth) / 2.0) * r.between(0.85, 1.15));
    }

    static int tens(double gold) {
        return (int) Math.max(10, Math.round(gold / 10) * 10);
    }

    /** From which depth level on a spell is common; before that it is rare. */
    static int level(SpellDef def) {
        int worth = worth(def);
        return worth < 110 ? 1 : worth < 170 ? 2 : 3;
    }

    /** A random spell of some sort; ones that belong deeper come up now and then. */
    static SpellDef pick(Rand r, int level, Predicate<SpellDef> which) {
        List<SpellDef> all = Spells.all().stream().filter(which).toList();
        double total = all.stream().mapToDouble(d -> weight(d, level)).sum();
        double at = r.next() * total;
        for (SpellDef d : all) {
            at -= weight(d, level);
            if (at < 0) {
                return d;
            }
        }
        return all.getLast();
    }

    private static double weight(SpellDef def, int level) {
        return 1.0 / (1 + 4 * Math.max(0, level(def) - level));
    }
}
