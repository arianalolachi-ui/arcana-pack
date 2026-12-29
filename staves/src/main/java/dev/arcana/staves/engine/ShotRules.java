package dev.arcana.staves.engine;

import java.util.function.UnaryOperator;

/**
 * What a caster changes about their own shots, whatever staff they hold. The perks mod builds one of these from the
 * perks a player owns; {@link Shot} applies it.
 *
 * @param start          the modifiers every shot, and every trigger payload, starts from
 * @param perProjectile  applied to the shot's modifiers each time a projectile is played. A shot has one set of
 *                       modifiers, so in a multicast of two both projectiles get it twice (as in Noita)
 * @param castDelayDelta ticks added to the shot's cast delay each time a projectile is played
 * @param repeats        how many extra times each projectile played is fired, for free. Any dice are rolled by the
 *                       caller, so that {@link Shot#fire} stays a pure function
 * @param unlimitedUses  spells with limited uses don't run out, spent ones included, except those that
 *                       {@link SpellDef#staysLimited stay limited}
 */
public record ShotRules(Mods start, UnaryOperator<Mods> perProjectile, int castDelayDelta, int repeats,
                        boolean unlimitedUses) {

    /** Changes nothing. */
    public static final ShotRules NONE = new ShotRules(Mods.NONE, UnaryOperator.identity(), 0, 0);

    public ShotRules(Mods start, UnaryOperator<Mods> perProjectile, int castDelayDelta, int repeats) {
        this(start, perProjectile, castDelayDelta, repeats, false);
    }

    /** The same rules, with limited spells unlimited or not. */
    public ShotRules withUnlimitedUses(boolean on) {
        return new ShotRules(start, perProjectile, castDelayDelta, repeats, on);
    }
}
