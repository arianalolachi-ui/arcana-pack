package dev.arcana.staves.engine;

import java.util.function.UnaryOperator;

/**
 * Definition of one spell. Immutable. Build with the static factories, then register in {@link Spells}.
 *
 * @param castDelayDelta ticks added to (or, if negative, removed from) the wait after the cast
 * @param rechargeDelta  ticks added to the staff's recharge time
 * @param draw           how many following spells a MULTICAST draws, or how many a trigger spell draws
 * @param modifier       what a MODIFIER does to {@link Mods}; null for other kinds
 * @param trigger        NONE for ordinary spells
 * @param bolt           bolt numbers for projectile-style spells; null otherwise
 */
public record SpellDef(String id, String displayName, SpellKind kind, int manaCost,
                       int castDelayDelta, int rechargeDelta, int draw,
                       UnaryOperator<Mods> modifier, TriggerKind trigger, BoltParams bolt) {

    public static SpellDef bolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 0, null, TriggerKind.NONE, bolt);
    }

    /** A bolt that, on hitting something, casts the next spell in the row from the impact point. */
    public static SpellDef triggerBolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 1, null, TriggerKind.HIT, bolt);
    }

    /** Changes the next spell drawn (a modifier always draws one more spell after itself). */
    public static SpellDef modifier(String id, String name, int mana, UnaryOperator<Mods> fn) {
        return new SpellDef(id, name, SpellKind.MODIFIER, mana, 0, 0, 1, fn, TriggerKind.NONE, null);
    }

    /** Casts the next {@code draw} spells at the same moment. */
    public static SpellDef multicast(String id, String name, int mana, int draw) {
        return new SpellDef(id, name, SpellKind.MULTICAST, mana, 0, 0, draw, null, TriggerKind.NONE, null);
    }

    public SpellDef delays(int castDelayDelta, int rechargeDelta) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt);
    }
}
