package dev.arcana.staves.engine;

import java.util.function.UnaryOperator;

/**
 * Definition of one spell. Immutable. Build with the static factories, then register in {@link Spells}.
 *
 * @param castDelayDelta   ticks added to (or, if negative, removed from) the wait after the cast
 * @param rechargeDelta    ticks added to the staff's recharge time
 * @param draw             how many following spells a MULTICAST draws, or how many a trigger spell draws
 * @param modifier         what a MODIFIER does to the {@link Mods} of its shot (a MULTICAST or PROJECTILE may have one
 *                         too, e.g. extra spread); null otherwise
 * @param trigger          NONE for ordinary spells
 * @param bolt             bolt numbers for projectile-style spells; null otherwise
 * @param resetsCastDelay  playing it sets the shot's cast delay back to zero first (the staff's own included)
 * @param description      one line for the tooltip ("" for none)
 * @param addedTrigger     the trigger an Add Trigger / Add Timer gives the next projectile; NONE for other spells
 * @param maxUses          how often it can be cast until its uses are refilled; {@link #UNLIMITED} for most spells
 * @param staysLimited     a perk that makes limited spells unlimited leaves this one alone (the strongest ones)
 * @param row              what a spell of kind OTHER does to the staff's row; null for all others. A few
 *                         modifiers and utility spells have one too
 */
public record SpellDef(String id, String displayName, SpellKind kind, int manaCost,
                       int castDelayDelta, int rechargeDelta, int draw,
                       UnaryOperator<Mods> modifier, TriggerKind trigger, BoltParams bolt,
                       boolean resetsCastDelay, String description, TriggerKind addedTrigger,
                       int maxUses, boolean staysLimited, RowEffect row) {

    /** {@link #maxUses} of a spell that never runs out. */
    public static final int UNLIMITED = -1;
    /** {@link #draw} of a multicast that casts everything still to come in this pass over the row. */
    public static final int DRAW_ALL = Integer.MAX_VALUE;

    /** Any spell that doesn't work on the row. */
    public SpellDef(String id, String displayName, SpellKind kind, int manaCost, int castDelayDelta, int rechargeDelta,
                    int draw, UnaryOperator<Mods> modifier, TriggerKind trigger, BoltParams bolt,
                    boolean resetsCastDelay, String description, TriggerKind addedTrigger, int maxUses,
                    boolean staysLimited) {
        this(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw, modifier, trigger, bolt,
                resetsCastDelay, description, addedTrigger, maxUses, staysLimited, null);
    }

    public static SpellDef bolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 0, null, TriggerKind.NONE, bolt, false, "",
                TriggerKind.NONE, UNLIMITED, false);
    }

    /** A bolt that, on hitting something, casts the next spell in the row from the impact point. */
    public static SpellDef triggerBolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 1, null, TriggerKind.HIT, bolt, false, "",
                TriggerKind.NONE, UNLIMITED, false);
    }

    /** A bolt that casts the next spell in the row a moment after it's cast, from wherever it is then. */
    public static SpellDef timerBolt(String id, String name, int mana, BoltParams bolt) {
        return new SpellDef(id, name, SpellKind.PROJECTILE, mana, 0, 0, 1, null, TriggerKind.TIMER, bolt, false, "",
                TriggerKind.NONE, UNLIMITED, false);
    }

    /** The same projectile under another id, casting the next {@code draws} spells when {@code when} says. */
    public SpellDef with(TriggerKind when, int draws, String id, String name, int mana) {
        return new SpellDef(id, name, kind, mana, castDelayDelta, rechargeDelta, draws, modifier, when, bolt,
                resetsCastDelay, description, addedTrigger, maxUses, staysLimited);
    }

    /** Changes every projectile of its shot (a modifier always draws one more spell after itself). */
    public static SpellDef modifier(String id, String name, int mana, UnaryOperator<Mods> fn) {
        return new SpellDef(id, name, SpellKind.MODIFIER, mana, 0, 0, 1, fn, TriggerKind.NONE, null, false, "",
                TriggerKind.NONE, UNLIMITED, false);
    }

    /** Fires the next projectile in the row with this trigger, see {@link Shot}. */
    public static SpellDef addTrigger(String id, String name, int mana, TriggerKind added) {
        return new SpellDef(id, name, SpellKind.MODIFIER, mana, 0, 0, 0, null, TriggerKind.NONE, null, false, "",
                added, UNLIMITED, false);
    }

    /** Casts the next {@code draw} spells at the same moment. */
    public static SpellDef multicast(String id, String name, int mana, int draw) {
        return new SpellDef(id, name, SpellKind.MULTICAST, mana, 0, 0, draw, null, TriggerKind.NONE, null, false,
                "", TriggerKind.NONE, UNLIMITED, false);
    }

    /** Casts the next {@code draw} spells at the same moment, with {@code spreadDeg} more spread. */
    public static SpellDef scatter(String id, String name, int mana, int draw, double spreadDeg) {
        return new SpellDef(id, name, SpellKind.MULTICAST, mana, 0, 0, draw, m -> m.addSpread(spreadDeg),
                TriggerKind.NONE, null, false, "",
                TriggerKind.NONE, UNLIMITED, false);
    }

    /** Works on the staff's row, see {@link RowSpells}. */
    public static SpellDef row(String id, String name, int mana, RowEffect effect) {
        return row(id, name, SpellKind.OTHER, mana, effect);
    }

    /** The same for a spell that counts as another kind. */
    public static SpellDef row(String id, String name, SpellKind kind, int mana, RowEffect effect) {
        return new SpellDef(id, name, kind, mana, 0, 0, 0, null, TriggerKind.NONE, null, false, "",
                TriggerKind.NONE, UNLIMITED, false, effect);
    }

    public SpellDef delays(int castDelayDelta, int rechargeDelta) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger, maxUses, staysLimited, row);
    }

    /** Also changes the modifiers of its shot when played. */
    public SpellDef changes(UnaryOperator<Mods> fn) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                fn, trigger, bolt, resetsCastDelay, description, addedTrigger, maxUses, staysLimited, row);
    }

    public SpellDef resetCastDelay() {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, true, description, addedTrigger, maxUses, staysLimited, row);
    }

    /** Several projectiles of the next spell, for {@link RowEffect#MORE_OF_NEXT}. */
    SpellDef count(int n) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, n,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger, maxUses, staysLimited, row);
    }

    public SpellDef desc(String text) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, text, addedTrigger, maxUses, staysLimited, row);
    }

    /** Can be cast {@code n} times, then it is spent until its uses are refilled. */
    public SpellDef uses(int n) {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger, n, staysLimited, row);
    }

    /** Limited even for a caster whose other spells aren't. */
    public SpellDef alwaysLimited() {
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger, maxUses, true, row);
    }

    /** The same projectile, flying for {@code ticks}. */
    public SpellDef lasting(int ticks) {
        BoltParams b = bolt;
        return new SpellDef(id, displayName, kind, manaCost, castDelayDelta, rechargeDelta, draw, modifier, trigger,
                new BoltParams(b.speed(), ticks, b.damage(), b.gravity(), b.igniteSeconds(), b.particle(), b.bounces(),
                        b.explosion(), b.explodeOnExpire(), b.effect(), b.effectPower(), b.blastHurtsCaster(), b.flight(),
                        b.area(), b.shards(), b.matter()), resetsCastDelay, description, addedTrigger, maxUses, staysLimited);
    }

    /** Listed and counted as another kind: a field that stays where it's cast is an AREA, a helper cast a UTILITY. */
    public SpellDef as(SpellKind other) {
        return new SpellDef(id, displayName, other, manaCost, castDelayDelta, rechargeDelta, draw,
                modifier, trigger, bolt, resetsCastDelay, description, addedTrigger, maxUses, staysLimited);
    }

    public boolean limited() {
        return maxUses >= 0;
    }
}
