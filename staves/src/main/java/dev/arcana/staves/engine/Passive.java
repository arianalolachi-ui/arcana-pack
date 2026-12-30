package dev.arcana.staves.engine;

import java.util.EnumSet;
import java.util.Set;

/** What a spell of the kind {@link SpellKind#PASSIVE} does for whoever holds its staff. Its spell has the same name. */
public enum Passive {
    /** Lights up what is around. */
    TORCH,
    /** Brighter, but it shocks whoever comes close, and its holder when they are wet. */
    SPARK_TORCH,
    /** Turns away foes' shots from all sides, a few at a time. */
    WARD,
    /** The same, but only in front. */
    FRONT_WARD,
    /** A little spirit that shoots at foes; the more health its holder has lost, the harder. */
    WISP;

    /** The most of a ward's strength, and what it gets back each tick. One turned shot costs 1. */
    public static final double WARD_HOLDS = 5.0;
    public static final double WARD_REGAINS = 0.025;

    /** The passive spells on a staff, those it always casts included. A second one of a kind adds nothing. */
    public static Set<Passive> on(Loadout staff) {
        Set<Passive> all = EnumSet.noneOf(Passive.class);
        for (Passive p : values()) {
            if (staff.row().contains(p.spell()) || staff.alwaysCast().contains(p.spell())) {
                all.add(p);
            }
        }
        return all;
    }

    public SpellDef spell() {
        return Spells.get(name().toLowerCase(java.util.Locale.ROOT));
    }

    /** The damage of a wisp's shot: a step more for each quarter of health its holder has lost. */
    public static double wispDamage(double health, double maxHealth) {
        double lost = maxHealth <= 0 ? 0 : Math.clamp(1.0 - health / maxHealth, 0.0, 1.0);
        return 2.0 + 2.0 * Math.floor(lost * 4.0);
    }
}
