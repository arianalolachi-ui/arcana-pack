package dev.arcana.staves.engine;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/**
 * Which spells turn up how deep: on found staffs (StaffGenerator) and in the world mod's shops. Noita lists the depths
 * and chances of every spell by hand; ours follow from what a spell is worth, so a new spell needs no entry here.
 */
public final class SpellDepth {

    private SpellDepth() {
    }

    /** Worth of a spell, going by its mana, its kind and whether it runs out. */
    public static int worth(SpellDef def) {
        double kind = switch (def.kind()) {
            case PROJECTILE -> 60;
            case MODIFIER -> 80;
            default -> 70;
        };
        // "All of them" draws no more than the biggest staff holds.
        int draws = Math.clamp(def.draw(), 0, StaffStats.MAX_CAPACITY);
        return (int) (kind + 4 * Math.abs(def.manaCost()) + (def.limited() ? 40 : 0) + 10 * draws);
    }

    /** Whether it can be found, bought or cast by chance. The one that ends everything can't. */
    public static boolean turnsUp(SpellDef def) {
        return def != Spells.LAST_PAGE;
    }

    /** From which depth level on (1 to 3) a spell is common; before that it is rare. */
    public static int level(SpellDef def) {
        int worth = worth(def);
        return worth < 110 ? 1 : worth < 170 ? 2 : 3;
    }

    /**
     * A random spell of some sort, or null if there is none; ones that belong deeper come up now and then.
     *
     * @param random numbers from 0 (included) to 1 (not included)
     */
    public static SpellDef pick(DoubleSupplier random, int level, Predicate<SpellDef> which) {
        List<SpellDef> all = Spells.all().stream().filter(SpellDepth::turnsUp).filter(which).toList();
        double at = random.getAsDouble() * all.stream().mapToDouble(d -> weight(d, level)).sum();
        for (SpellDef d : all) {
            at -= weight(d, level);
            if (at < 0) {
                return d;
            }
        }
        return all.isEmpty() ? null : all.getLast();
    }

    private static double weight(SpellDef def, int level) {
        int early = Math.max(0, level(def) - level);
        return 1.0 / (1 + 4 * early * early); // most spells are strong ones, so this has to fall off steeply
    }
}
