package dev.arcana.world.engine;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;

import java.util.ArrayList;
import java.util.List;

/**
 * A random staff for a depth level, from a seed. A simple stand-in: the real generator belongs to the staves mod, and
 * {@code rest.Goods.staff} is the only place that has to change when it is there. All numbers are ours.
 */
public record StaffRoll(StaffTier look, StaffStats stats, List<String> spells) {

    private static final double SHUFFLE_CHANCE = 0.5;
    /** A shuffle staff is stronger for its level, to make up for its moods. */
    private static final double SHUFFLE_BONUS = 1.3;
    private static final double MODIFIER_CHANCE = 0.4;

    /** @param ordered never a shuffle staff */
    public static StaffRoll roll(long seed, int level, boolean ordered) {
        Rand r = new Rand(seed);
        boolean shuffle = !ordered && r.chance(SHUFFLE_CHANCE);
        double good = shuffle ? SHUFFLE_BONUS : 1.0;
        int capacity = (int) Math.round((1.5 + level + r.between(0, 2.5)) * good);
        StaffStats stats = new StaffStats(capacity,
                Math.round((40 + 40 * level) * r.between(0.7, 1.3) * good),
                Math.round((8 + 9 * level) * r.between(0.7, 1.3) * good),
                (int) Math.round(Math.max(1, (13 - 1.5 * level) * r.between(0.5, 1.4) / good)),
                (int) Math.round(Math.max(4, (42 - 5.0 * level) * r.between(0.5, 1.4) / good)),
                Math.round(r.between(-1, 7)),
                r.chance(0.15) && capacity > 3 ? 2 : 1, shuffle, r.between(0.9, 1.2));
        return new StaffRoll(StaffTier.values()[Math.clamp(level - 1, 0, StaffTier.values().length - 1)], stats,
                spells(r, level, capacity));
    }

    /** One kind of projectile in part of the slots, now and then with a modifier in front. */
    private static List<String> spells(Rand r, int level, int capacity) {
        List<String> row = new ArrayList<>();
        if (capacity > 2 && r.chance(MODIFIER_CHANCE)) {
            row.add(Prices.pick(r, level, d -> d.kind() == SpellKind.MODIFIER).id());
        }
        SpellDef bolt = Prices.pick(r, level, d -> d.kind() == SpellKind.PROJECTILE);
        int bolts = 1 + r.below(Math.max(1, capacity - row.size()));
        for (int i = 0; i < bolts; i++) {
            row.add(bolt.id());
        }
        assert row.stream().allMatch(id -> Spells.get(id) != null);
        return List.copyOf(row);
    }
}
