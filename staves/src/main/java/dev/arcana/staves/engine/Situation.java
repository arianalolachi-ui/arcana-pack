package dev.arcana.staves.engine;

import java.util.List;

/**
 * What a shot can depend on besides the staff and its caster's rules.
 *
 * @param manyFoes        for {@link RowEffect#IF_FOES}
 * @param manyProjectiles for {@link RowEffect#IF_PROJECTILES}
 * @param wounded         for {@link RowEffect#IF_WOUNDED}
 * @param borrowed        the spells on the other staffs the caster carries
 * @param health          the caster's health in the pack's points, of which players start with 100
 * @param gold            what the caster has in their purse
 * @param luck            decides everything random, so that {@link Shot#fire} stays a pure function; 0 = not known (the
 *                        aim preview), and then random spells do nothing
 */
public record Situation(boolean manyFoes, boolean manyProjectiles, boolean wounded, List<SpellDef> borrowed, double health,
                        int gold, long luck) {

    public static final Situation NONE = new Situation(false, false, false, List.of(), 100.0, 0, 0L);
}
