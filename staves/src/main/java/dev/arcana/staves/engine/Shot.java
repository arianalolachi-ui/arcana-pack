package dev.arcana.staves.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * One pull of the trigger on a staff. Pure function: give it the staff, its spell row, where it is
 * in that row and how much mana it has, and it says what to fire and where the staff is afterwards.
 * Holding the use button just calls it again whenever the wait is over.
 *
 * <p>Rules (taken from how Noita's wand model behaves, rewritten from scratch; every number is tunable):
 * <ul>
 *   <li>A shot draws {@link StaffStats#spellsPerCast} spells from the current position (normally 1) and the staff
 *       moves past them. The next shot carries on from there, so a held button walks along the row.</li>
 *   <li>A modifier draws one more spell after itself and applies to it; a multicast draws several at
 *       once. A modifier affects every projectile of its shot, those drawn before it included, and nothing in
 *       other shots.</li>
 *   <li>A trigger spell draws its payload from the following spells. The payload is a shot of its own: its modifiers
 *       stay inside it, the outer shot's don't reach it, and the cast delay of its spells (or a reset of it) doesn't
 *       count for the staff. Its mana and recharge changes do.</li>
 *   <li>Add Trigger / Add Timer draw nothing. They look ahead in the row, never wrapping, for the next projectile and
 *       fire it with their trigger (instead of its own, if it has one). The spells looked past are set aside with it,
 *       unpaid: modifiers among them still apply, multicasts and other Add Triggers do nothing. The projectile is
 *       fired, not played, so its own delay, recharge and other changes don't count. Its payload is then drawn as for
 *       any trigger. If only modifiers and multicasts are left for a payload, the projectile is played as an ordinary
 *       one instead, still unpaid. With no projectile ahead nothing is fired and the spells stay in the row, though
 *       the modifiers looked at have changed the shot.</li>
 *   <li>A multicast or projectile may also change the shot's modifiers (the scatter spells and the chainsaw add
 *       spread). A formation sets the shape the shot leaves in ({@link Formation}); of several, the first one
 *       decides.</li>
 *   <li>A spell that resets the cast delay (the chainsaw) sets the shot's delay, the staff's own included, back to
 *       zero before adding its own change.</li>
 *   <li>Each spell costs mana from the staff's own pool when it is drawn. A spell that cannot be
 *       afforded is skipped (it "fizzles") and the next spell is drawn in its place.</li>
 *   <li><b>Wrap-around.</b> When a modifier, multicast or trigger needs another spell and the row has
 *       run out, it draws from the start of the row instead: the spells used earlier in this pass (and
 *       any skipped for mana), in slot order. Spells already in the current shot are not available, so
 *       a spell can never draw itself. A wrap ends the pass: the staff recharges after that shot even
 *       if spells were left over. The shot's own first draw never wraps. After a skipped spell, the
 *       replacement search does not wrap either; only a fresh draw that finds the row empty does.</li>
 *   <li><b>Shuffle.</b> A shuffle staff draws in a random order that lasts one pass ({@link Loadout#order}). A wrap
 *       shuffles the spells that come back too.</li>
 *   <li>The wait after a shot is the staff's cast delay plus the delay change of every spell drawn outside a
 *       payload, never below zero.</li>
 *   <li>Recharge changes from spells collect across the whole pass. When a shot runs the row out (or
 *       wraps), the staff reloads: the wait is the larger of the cast delay and the recharge time (base
 *       plus collected changes), and the staff is back at the start. The larger-wins rule is an
 *       assumption, see docs/DESIGN.md.</li>
 *   <li><b>Limited uses.</b> A spell with limited uses ({@link SpellDef#maxUses}) loses one each time it is cast in a
 *       shot that plays a projectile, in a payload or not; utility spells lose one either way. The projectile an Add
 *       Trigger fires loses one too. A spell without uses left counts as an empty slot until it is refilled.</li>
 *   <li><b>Always cast.</b> A staff's always-cast spells ({@link Loadout#alwaysCast}) are played at the start of every
 *       shot and belong to it: a modifier among them changes the whole shot, a projectile is fired along with it, and
 *       their delays and recharge changes count. They cost no mana (one that gives mana does give it) and never run
 *       out. While they play, whatever draws a single spell draws nothing, so an always-cast modifier doesn't take
 *       a spell of its own and an always-cast trigger has no payload; a multicast does draw its several spells. A staff
 *       with nothing else recharges after every shot.</li>
 *   <li>Some spells work on the row itself: requirements, copies, splits, the refresh. See {@link RowSpells}.</li>
 *   <li>The caster can bring {@link ShotRules} of their own (perks): values every shot and payload starts from, and
 *       changes made each time a projectile is played (not when an Add Trigger fires one).</li>
 * </ul>
 *
 * <p>Inside a shot the row is handled as three groups of slot numbers, like Noita's deck, discard pile
 * and hand: {@code drawPile} (still to come this pass, in order), {@code used} (drawn in earlier shots
 * of this pass, skipped for mana, or set aside by an Add Trigger) and the slots played in this shot (in
 * neither list). Between shots only the position is saved, and what a requirement set aside further
 * on: without a wrap the draw pile is always the tail of the pass's order, less those.
 *
 * <p>No Minecraft types here, so it can be tested with plain Java.
 */
public final class Shot {

    /** Most spells one shot can cast, copies included: copies of copies and splits of splits grow fast. */
    static final int MAX_ACTS = 600;

    private final Loadout staff;
    final List<SpellDef> row;
    final ArrayDeque<Integer> drawPile = new ArrayDeque<>();
    final List<Integer> used = new ArrayList<>();
    private boolean wrapped;
    double mana;
    double health;
    int gold;
    /** Decides how a shuffle staff's spells come back in a wrap; changes with each one. */
    private long wrapSeed;

    int rechargeAcc;
    private int fizzles;
    private ShotRules rules = ShotRules.NONE;
    /** The spell played last, in the row or not: what a caster's rules repeat. */
    private SpellDef last;
    /** True while the staff's always-cast spells play. */
    private boolean always;
    /** Slots that did something in this shot, in order (payloads and modifiers included, skipped spells not). */
    private final List<Integer> played = new ArrayList<>();

    /** What one shot builds up as its spells are drawn. A trigger's payload is a shot of its own, so it has its own. */
    static final class State {
        Mods mods;
        int castDelay;
        final List<Emission> fired = new ArrayList<>();

        State(Mods start) {
            mods = start;
        }

        /** What the shot fires, each with all of the shot's modifiers, also those drawn after it. */
        List<Emission> emissions() {
            return fired.stream().map(e -> new Emission(e.spell(), mods, e.trigger(), e.payload())).toList();
        }
    }

    /** Slots drawn and played in this shot, unlike {@link #played} without what an Add Trigger set aside. */
    private final List<Integer> hand = new ArrayList<>();
    private final List<Integer> usesSpent = new ArrayList<>();
    final int[] uses;
    /** The spells played so far, in order, the staff's always-cast ones included. */
    final List<SpellDef> cards = new ArrayList<>();
    /** The order of this pass and what decided it; a refresh of a shuffle staff makes a new one. */
    private List<Integer> order;
    private long seed;
    private boolean refreshed;
    /** While set, nothing is drawn: some spells copy others that way. */
    boolean noDraws;
    boolean alternate;
    private long luck;
    private int acts;
    private final RowSpells rowSpells;
    private boolean projectilePlayed;

    private Shot(Loadout staff, List<Integer> order, WandState from, double mana, Situation situation) {
        this.staff = staff;
        this.order = order;
        this.seed = from.seed();
        this.alternate = from.alternate();
        this.luck = situation.luck();
        this.health = situation.health();
        this.gold = situation.gold();
        this.rowSpells = new RowSpells(this, situation);
        this.row = staff.row();
        this.mana = mana;
        this.wrapSeed = WandState.nextSeed(~from.seed());
        this.uses = staff.uses().stream().mapToInt(Integer::intValue).toArray();
        for (int i = 0; i < order.size(); i++) {
            if (!staff.spent(order.get(i))) {
                (i < from.pos() || from.skipped().contains(order.get(i)) ? used : drawPile).add(order.get(i));
            }
        }
    }

    /** A shot by a caster without {@link ShotRules} of their own. */
    public static ShotResult fire(StaffStats stats, List<SpellDef> deck, WandState state, double mana) {
        return fire(new Loadout(stats, deck), state, mana, ShotRules.NONE);
    }

    /** With another number of spells per cast than the staff's own. */
    public static ShotResult fire(StaffStats stats, List<SpellDef> deck, WandState state, double mana,
                                  int spellsPerCast) {
        return fire(stats, deck, state, mana, spellsPerCast, ShotRules.NONE);
    }

    public static ShotResult fire(StaffStats stats, List<SpellDef> deck, WandState state, double mana,
                                  int spellsPerCast, ShotRules rules) {
        return fire(new Loadout(stats.withSpellsPerCast(spellsPerCast), deck), state, mana, rules);
    }

    /** @param rules what the caster changes about the shot, whatever staff they hold (their perks) */
    public static ShotResult fire(Loadout loadout, WandState state, double mana, ShotRules rules) {
        return fire(loadout, state, mana, rules, Situation.NONE);
    }

    /** @param situation what is going on around the caster, for spells that depend on it */
    public static ShotResult fire(Loadout loadout, WandState state, double mana, ShotRules rules, Situation situation) {
        Loadout staff = rules.unlimitedUses() ? loadout.unlimited() : loadout;
        WandState start = new WandState(0, 0, state.seed(), state.alternate(), List.of());
        if (!staff.canFire()) {
            return new ShotResult(List.of(), 0, 0.0, mana, 0, false, start, List.of(), List.of(), 0.0, 0);
        }
        StaffStats stats = staff.stats();
        // A saved position past the end of the row (the row was edited) starts the pass over.
        WandState from = state.pos() >= 0 && state.pos() < staff.row().size() ? state : start;
        List<Integer> order = staff.order(from);

        Shot shot = new Shot(staff, order, from, Math.max(0.0, mana), situation);
        shot.rechargeAcc = from.rechargeAcc();
        shot.rules = rules;
        // The staff's own cast delay, spread (the glue adds it) and speed belong to the shot itself, not to payloads.
        State root = new State(rules.start().scaleSpeed(stats.speedMult()));
        root.castDelay = stats.castDelayTicks();
        shot.always = true;
        staff.alwaysCast().forEach(s -> shot.playAlways(s, root));
        shot.always = false;
        shot.draw(stats.spellsPerCast(), false, root);

        shot.spendUses();
        int delay = Math.max(0, root.castDelay);
        boolean reloaded = shot.drawPile.isEmpty() || shot.wrapped;
        int wait;
        WandState next;
        if (reloaded) {
            wait = Math.max(delay, Math.max(0, stats.rechargeTicks() + shot.rechargeAcc));
            next = new WandState(0, 0, stats.shuffle() ? WandState.nextSeed(shot.seed) : from.seed(), shot.alternate,
                    List.of());
        } else {
            wait = delay;
            int pos = shot.order.indexOf(shot.drawPile.peekFirst());
            next = new WandState(pos, shot.rechargeAcc, shot.seed, shot.alternate, shot.skippedAfter(pos));
        }
        return new ShotResult(root.emissions(), shot.fizzles, Math.max(0.0, mana) - shot.mana,
                shot.mana, wait, reloaded, next,
                List.copyOf(shot.played), List.copyOf(shot.usesSpent), situation.health() - shot.health,
                situation.gold() - shot.gold);
    }

    /**
     * Draws {@code n} spells into the shot {@code st}. A spell that cannot be afforded is skipped and the
     * following ones are tried in its place. {@code canWrap} is false only for the shot's own draw.
     */
    void draw(int n, boolean canWrap, State st) {
        if (noDraws || always && n == 1) {
            return;
        }
        for (int i = 0; i < n; i++) {
            if (!drawOne(canWrap, st)) {
                while (!drawPile.isEmpty() && !drawOne(canWrap, st)) {
                    // keep trying the next spell until one is affordable or the row runs out
                }
            }
        }
    }

    /** @return false if the drawn spell was skipped for mana (so a replacement should be tried) */
    private boolean drawOne(boolean canWrap, State st) {
        if (drawPile.isEmpty()) {
            if (!canWrap || refreshed) {
                return true;
            }
            if (staff.stats().shuffle()) {
                Loadout.shuffle(used, wrapSeed);
                wrapSeed = WandState.nextSeed(wrapSeed);
            } else {
                used.sort(null);
            }
            drawPile.addAll(used);
            used.clear();
            wrapped = true;
            if (drawPile.isEmpty()) {
                return true;
            }
        }
        int slot = drawPile.pollFirst();
        SpellDef s = row.get(slot);
        if (s.manaCost() > mana) {
            fizzles++;
            used.add(slot);
            return false;
        }
        if (uses[slot] == 0) {
            return false; // its last use went to an Add Trigger earlier in this shot
        }
        played.add(slot);
        hand.add(slot);
        playCard(s, st);
        return true;
    }

    /** A spell that belongs to the staff: free, but one that gives mana still does. */
    private void playAlways(SpellDef s, State st) {
        mana += Math.max(0, s.manaCost()); // play() takes it off again
        playCard(s, st);
    }

    private void playCard(SpellDef s, State st) {
        last = s;
        cards.add(s);
        projectilePlayed |= castable(s) && s.kind() != SpellKind.UTILITY;
        play(s, st);
        if (s.bolt() != null) {
            applyRules(st);
        }
    }

    /** What the caster's {@link ShotRules} do each time a projectile is played. */
    private void applyRules(State st) {
        st.mods = rules.perProjectile().apply(st.mods);
        st.castDelay += rules.castDelayDelta();
        for (int i = 0; i < rules.repeats(); i++) {
            // The last spell played, once more and for free. After a plain projectile that is the projectile; after a
            // trigger it is the last spell of its payload, which then flies from the staff (as in Noita).
            mana += last.manaCost(); // play() takes it off again
            play(last, st);
        }
    }

    private void play(SpellDef s, State st) {
        mana -= s.manaCost();
        act(s, st, 0, 1);
    }

    /**
     * What a spell does, apart from what it costs: a copy of it does just this. For the last two and the result see
     * {@link RowSpells#act}.
     */
    int act(SpellDef s, State st, int depth, int split) {
        if (++acts > MAX_ACTS) {
            return 0;
        }
        if (s.row() != null) {
            return rowSpells.act(s, st, depth, split);
        }
        affectShot(s, st);
        switch (s.kind()) {
            case MODIFIER -> {
                if (s.addedTrigger() != TriggerKind.NONE) {
                    fireNextWith(s.addedTrigger(), st);
                } else {
                    draw(1, true, st);
                }
            }
            case PASSIVE -> draw(1, true, st);
            case MULTICAST -> {
                draw(s.draw() == SpellDef.DRAW_ALL ? drawPile.size() : s.draw(), true, st);
                changeMods(s, st); // after the draws, so that the outer one of two formations decides the shape
            }
            default -> fire(s, s.trigger(), drawPayload(s.trigger(), s.draw()), st);
        }
        return 0;
    }

    /** The spells that come later in this pass's order than this, but aren't in the draw pile any more. */
    private List<Integer> skippedAfter(int pos) {
        return order.stream().skip(pos).filter(slot -> uses[slot] != 0 && !drawPile.contains(slot)).toList();
    }

    /** Moves the next {@code n} spells of the row aside, unplayed. */
    void setAside(int n) {
        for (int i = 0; i < n && !drawPile.isEmpty(); i++) {
            used.add(drawPile.pollFirst());
        }
    }

    /** Puts all spells back in the row, once a shot; a second time only sets them aside. */
    void refresh() {
        used.addAll(hand);
        hand.clear();
        cards.clear();
        setAside(Integer.MAX_VALUE);
        if (refreshed) {
            return;
        }
        refreshed = true;
        if (staff.stats().shuffle()) {
            seed = WandState.nextSeed(seed);
            order = staff.order(new WandState(0, 0, seed));
        }
        order.stream().filter(used::contains).forEach(drawPile::add);
        used.clear();
    }

    int baseRecharge() {
        return staff.stats().rechargeTicks();
    }

    /** Whether random things can be decided, see {@link Situation#luck}. */
    boolean lucky() {
        return luck != 0;
    }

    /** A random number from 0 up to but not including {@code n}. */
    int roll(int n) {
        luck = WandState.nextSeed(luck);
        return (int) Long.remainderUnsigned(luck, n);
    }

    /** Adds a projectile to the shot; {@link State#emissions} gives it its modifiers once the shot is complete. */
    static void fire(SpellDef s, TriggerKind trigger, List<Emission> payload, State st) {
        st.fired.add(new Emission(s, Mods.NONE, trigger, payload));
    }

    /** What playing a spell changes about its shot, apart from mana and what it draws or fires. */
    void affectShot(SpellDef s, State st) {
        if (s.resetsCastDelay()) {
            st.castDelay = 0;
        }
        st.castDelay += s.castDelayDelta();
        rechargeAcc += s.rechargeDelta();
        if (s.kind() != SpellKind.MULTICAST && s.row() == null) {
            changeMods(s, st);
        }
    }

    static void changeMods(SpellDef s, State st) {
        if (s.modifier() != null) {
            st.mods = s.modifier().apply(st.mods);
        }
    }

    /** Add Trigger / Add Timer: fires the next projectile in the row with the {@code added} trigger (class rules). */
    private void fireNextWith(TriggerKind added, State st) {
        List<Integer> effective = new ArrayList<>();
        int seen = 0;
        SpellDef target = null;
        for (int slot : drawPile) {
            seen++;
            SpellDef s = row.get(slot);
            if (uses[slot] == 0) {
                continue; // spent earlier in this shot
            }
            if (castable(s)) {
                target = s;
                effective.add(slot);
                break;
            }
            if (s.kind() == SpellKind.MODIFIER && s.addedTrigger() == TriggerKind.NONE) {
                noDraws = true;
                act(s, st, 0, 1);
                noDraws = false;
                effective.add(slot);
            }
        }
        if (target == null || target.bolt() == null) {
            return;
        }
        spendUse(effective.getLast());
        for (int i = 0; i < seen; i++) {
            used.add(drawPile.pollFirst());
        }
        played.addAll(effective);
        if (drawPile.stream().anyMatch(slot -> castable(row.get(slot)))) {
            fire(target, added, drawPayload(added, 1), st);
        } else {
            affectShot(target, st);
            fire(target, target.trigger(), List.of(), st);
        }
    }

    /** Takes a use off the limited spells this shot cast. A shot without any projectile only costs utility spells one. */
    private void spendUses() {
        for (int slot : hand) {
            SpellDef s = row.get(slot);
            if (projectilePlayed || s.kind() == SpellKind.UTILITY || s.kind() == SpellKind.OTHER
                    || s.addedTrigger() != TriggerKind.NONE) {
                spendUse(slot);
            }
        }
    }

    void spendUse(int slot) {
        if (uses[slot] > 0) {
            uses[slot]--;
            usesSpent.add(slot);
        }
    }

    /** Whether a spell does something by itself, rather than only changing or drawing others. */
    private static boolean castable(SpellDef s) {
        return s.kind() != SpellKind.MODIFIER && s.kind() != SpellKind.MULTICAST && s.kind() != SpellKind.OTHER
                && s.kind() != SpellKind.PASSIVE;
    }

    private List<Emission> drawPayload(TriggerKind trigger, int count) {
        if (trigger == TriggerKind.NONE) {
            return List.of();
        }
        State payload = new State(rules.start());
        draw(Math.max(1, count), true, payload);
        return payload.emissions();
    }
}
