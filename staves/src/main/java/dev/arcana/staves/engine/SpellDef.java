package dev.arcana.staves.engine;

import java.util.function.UnaryOperator;

/**
 * Definition of one spell. Immutable. Build with the static factories, then register in {@link Spells}.
 *
 * @param castDelayDelta   ticks added to (or, if negative, removed from) the wait after the cast
 * @param rechargeDelta    ticks added to the staff's recharge time
 * @param draw             how many following spells a MULTICAST draws, or how many a trigger spell draws
 * @param modifier         what a MODIFIER does to {@link Mods} (a MULTICAST may have one too, applied to the spells
 *                         it draws, e.g. extra spread; so may a PROJECTILE, applied to itself and the spells drawn
 *                         after it in the shot); null otherwise
 * @param trigger          NONE for ordinary spells
 * @param bolt             bolt numbers for projectile-style spells; null otherwise
 * @param resetsCastDelay  playing it sets the shot's cast delay back to zero first (the staff's own included)
 * @param description      one line for the tooltip ("" for none)
 * @param addedTrigger     the trigger an Add Trigger / Add Timer gives the next projectile; NONE for other spells
 */
public record SpellDef(String id, String displayName, SpellKind kind, int manaCost,
                       int castDelayDelta, int rechargeDelta, int draw,
                       UnaryOperator<Mods> modifier, TriggerKind trigger, BoltParams bolt,
                       boolean resetsCastDelay, String description, TriggerKind addedTrigger) {

    public static SpellDef bolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 0, null, TriggerKind.NONE, bolt, false, "",
                TriggerKind.NONE);
    }

    /** A bolt that, on hitting something, casts the next spell in the row from the impact point. */
    public static SpellDef triggerBolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 1, null, TriggerKind.HIT, bolt, false, "",
                TriggerKind.NONE);
    }

    /** A bolt that casts the next spell in the row a moment after it's cast, from wherever it is then. */
    public static SpellDef timerBolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 1, null, TriggerKind.TIMER, bolt, false, "",
                TriggerKind.NONE);
    }

    /** Changes the next spell drawn (a modifier always draws one more spell after itself). */
    public static SpellDef modifier(String id, String name, int mana, UnaryOperator<Mods> fn) {
        return new SpellDef(id, name, SpellKind.MODIFIER, mana, 0, 0, 1, fn, TriggerKind.NONE, null, false, "",
                TriggerKind.NONE);
    }

    /** Fires the next projectile in the row with this trigger, see {@link Shot}. */
    public static SpellDef addTrigger(String id, String name, int mana, TriggerKind added) {
        return new SpellDef(id, name, SpellKind.MODIFIER, mana, 0, 0, 0, null, TriggerKind.NONE, null, false, "",
                added);
    }

    /** Casts the next {@code draw} spells at the same moment. */
    public static SpellDef multicast(String id, String name, int mana, int draw) {
        return new SpellDef(id, name, SpellKind.MULTICAST, mana, 0, 0, draw, null, TriggerKind.NONE, null, false,
                "", TriggerKind.NONE);
    }

    /** Casts the next {@code draw} spells at the same moment, with {@code spreadDeg} more spread. */
    public static SpellDef scatter(String id, String name, int mana, int draw, double spreadDeg) {
        return new SpellDef(id, name, SpellKind.MULTICAST, mana, 0, 0, draw, m -> m.addSpread(spreadDeg),
                TriggerKind.NONE, null, false, "",
                TriggerKind.NONE);
    }

    public SpellDef delays(int castDelayDelta, int rechargeDelta) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger);
    }

    /** Also changes the modifiers of its shot when played (for a projectile: its own and those drawn after it). */
    public SpellDef changes(UnaryOperator<Mods> fn) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                fn, trigger, bolt, resetsCastDelay, description, addedTrigger);
    }

    public SpellDef resetCastDelay() {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, true, description, addedTrigger);
    }

    public SpellDef desc(String text) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, text, addedTrigger);
    }
}
