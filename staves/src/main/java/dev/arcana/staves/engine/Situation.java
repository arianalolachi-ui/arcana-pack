package dev.arcana.staves.engine;

import java.util.List;

/**
 * What a shot can depend on besides the staff and its caster's rules.
 *
 * @param manyFoes        for {@link RowEffect#IF_FOES}
 * @param manyProjectiles for {@link RowEffect#IF_PROJECTILES}
 * @param wounded         for {@link RowEffect#IF_WOUNDED}
 * @param borrowed        the spells on the other staffs the caster carries
 * @param luck            decides everything random, so that {@link Shot#fire} stays a pure function; 0 = not known (the
 *                        aim preview), and then random spells do nothing
 */
public record Situation(boolean manyFoes, boolean manyProjectiles, boolean wounded, List<SpellDef> borrowed, long luck) {

    public static final Situation NONE = new Situation(false, false, false, List.of(), 0L);
}
