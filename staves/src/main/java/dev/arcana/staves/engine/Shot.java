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
 *   <li>A shot draws {@code drawCount} spells from the current position (normally 1) and the staff
 *       moves past them. The next shot carries on from there, so a held button walks along the row.</li>
 *   <li>A modifier draws one more spell after itself and applies to it; a multicast draws several at
 *       once. Modifiers only affect spells drawn in the same shot.</li>
 *   <li>A trigger spell draws its payload from the following spells, with fresh modifiers.</li>
 *   <li>Add Trigger / Add Timer draw nothing. They look ahead in the row, never wrapping, for the next projectile and
 *       fire it with their trigger (instead of its own, if it has one). The spells looked past are set aside with it,
 *       unpaid: modifiers among them still apply, multicasts and other Add Triggers do nothing. The projectile is
 *       fired, not played, so its own delay, recharge and other changes don't count. Its payload is then drawn as for
 *       any trigger. If only modifiers and multicasts are left for a payload, the projectile is played as an ordinary
 *       one instead, still unpaid. With no projectile ahead nothing is fired and the spells stay in the row, though
 *       the modifiers looked at have changed the shot.</li>
 *   <li>A multicast or projectile may also change the shot's modifiers (the scatter spells and the chainsaw add
 *       spread).</li>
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
 *   <li>The wait after a shot is the staff's cast delay plus every drawn spell's delay change,
 *       never below zero.</li>
 *   <li>Recharge changes from spells collect across the whole pass. When a shot runs the row out (or
 *       wraps), the staff reloads: the wait is the larger of the cast delay and the recharge time (base
 *       plus collected changes), and the staff is back at the start. The larger-wins rule is an
 *       assumption, see docs/DESIGN.md.</li>
 * </ul>
 *
 * <p>Inside a shot the row is handled as three groups of slot numbers, like Noita's deck, discard pile
 * and hand: {@code drawPile} (still to come this pass, in order), {@code used} (drawn in earlier shots
 * of this pass, skipped for mana, or set aside by an Add Trigger) and the slots played in this shot (in
 * neither list). Between shots only the position is saved: without a wrap the draw pile is always the
 * tail of the row.
 *
 * <p>No Minecraft types here, so it can be tested with plain Java.
 */
public final class Shot {

    private final List<SpellDef> row;
    private final ArrayDeque<Integer> drawPile = new ArrayDeque<>();
    private final List<Integer> used = new ArrayList<>();
    private boolean wrapped;
    private double mana;

    private int castDelay;
    private int rechargeAcc;
    private int fizzles;
    private final List<Emission> emissions = new ArrayList<>();
    /** Slots that did something in this shot, in order (payloads and modifiers included, skipped spells not). */
    private final List<Integer> played = new ArrayList<>();

    private Shot(List<SpellDef> row, int pos, double mana) {
        this.row = row;
        this.mana = mana;
        for (int slot = 0; slot < row.size(); slot++) {
            if (slot < pos) {
                used.add(slot);
            } else {
                drawPile.addLast(slot);
            }
        }
    }

    /** One spell per shot. */
    public static ShotResult fire(StaffStats stats, List<SpellDef> deck, WandState state, double mana) {
        return fire(stats, deck, state, mana, 1);
    }

    /**
     * @param drawCount how many spells one shot draws (1 for every staff so far; a future tier or
     *                  perk could raise it)
     */
    public static ShotResult fire(StaffStats stats, List<SpellDef> deck, WandState state, double mana,
                                  int drawCount) {
        if (deck.isEmpty()) {
            return new ShotResult(List.of(), 0, 0.0, mana, 0, false, WandState.START, List.of());
        }
        // A saved position past the end of the row (the row was edited) starts the pass over.
        WandState from = state.pos() >= 0 && state.pos() < deck.size() ? state : WandState.START;

        Shot shot = new Shot(List.copyOf(deck), from.pos(), Math.max(0.0, mana));
        shot.castDelay = stats.castDelayTicks();
        shot.rechargeAcc = from.rechargeAcc();
        shot.draw(Math.max(1, drawCount), false, new Mods[]{Mods.NONE}, shot.emissions);

        int delay = Math.max(0, shot.castDelay);
        boolean reloaded = shot.drawPile.isEmpty() || shot.wrapped;
        int wait;
        WandState next;
        if (reloaded) {
            wait = Math.max(delay, Math.max(0, stats.rechargeTicks() + shot.rechargeAcc));
            next = WandState.START;
        } else {
            wait = delay;
            next = new WandState(shot.drawPile.peekFirst(), shot.rechargeAcc);
        }
        return new ShotResult(List.copyOf(shot.emissions), shot.fizzles, Math.max(0.0, mana) - shot.mana,
                shot.mana, wait, reloaded, next,
                List.copyOf(shot.played));
    }

    /**
     * Draws {@code n} spells, adding what they produce to {@code out}. A spell that cannot be afforded is
     * skipped and the following ones are tried in its place. {@code mods} is a one-element holder so that
     * a modifier drawn here changes what later draws in the same shot see. {@code canWrap} is false only
     * for the shot's own draw.
     */
    private void draw(int n, boolean canWrap, Mods[] mods, List<Emission> out) {
        for (int i = 0; i < n; i++) {
            if (!drawOne(canWrap, mods, out)) {
                while (!drawPile.isEmpty() && !drawOne(canWrap, mods, out)) {
                    // keep trying the next spell until one is affordable or the row runs out
                }
            }
        }
    }

    /** @return false if the drawn spell was skipped for mana (so a replacement should be tried) */
    private boolean drawOne(boolean canWrap, Mods[] mods, List<Emission> out) {
        if (drawPile.isEmpty()) {
            if (!canWrap) {
                return true;
            }
            used.sort(null);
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
        played.add(slot);
        play(s, mods, out);
        return true;
    }

    private void play(SpellDef s, Mods[] mods, List<Emission> out) {
        mana -= s.manaCost();
        affectShot(s, mods);
        switch (s.kind()) {
            case MODIFIER -> {
                if (s.addedTrigger() != TriggerKind.NONE) {
                    fireNextWith(s.addedTrigger(), mods, out);
                } else {
                    draw(1, true, mods, out);
                }
            }
            case MULTICAST -> draw(s.draw(), true, mods, out);
            default -> {
                Mods m = mods[0];
                out.add(new Emission(s, m, s.trigger(), drawPayload(s.trigger(), s.draw())));
            }
        }
    }

    /** What playing a spell changes about its shot, apart from mana and what it draws or fires. */
    private void affectShot(SpellDef s, Mods[] mods) {
        if (s.resetsCastDelay()) {
            castDelay = 0;
        }
        castDelay += s.castDelayDelta();
        rechargeAcc += s.rechargeDelta();
        if (s.modifier() != null) {
            mods[0] = s.modifier().apply(mods[0]);
        }
    }

    /** Add Trigger / Add Timer: fires the next projectile in the row with the {@code added} trigger (class rules). */
    private void fireNextWith(TriggerKind added, Mods[] mods, List<Emission> out) {
        List<Integer> effective = new ArrayList<>();
        int seen = 0;
        SpellDef target = null;
        for (int slot : drawPile) {
            seen++;
            SpellDef s = row.get(slot);
            if (castable(s)) {
                target = s;
                effective.add(slot);
                break;
            }
            if (s.kind() == SpellKind.MODIFIER && s.addedTrigger() == TriggerKind.NONE) {
                affectShot(s, mods);
                effective.add(slot);
            }
        }
        if (target == null || target.bolt() == null) {
            return;
        }
        for (int i = 0; i < seen; i++) {
            used.add(drawPile.pollFirst());
        }
        played.addAll(effective);
        if (drawPile.stream().anyMatch(slot -> castable(row.get(slot)))) {
            Mods m = mods[0];
            out.add(new Emission(target, m, added, drawPayload(added, 1)));
        } else {
            affectShot(target, mods);
            out.add(new Emission(target, mods[0], target.trigger(), List.of()));
        }
    }

    /** Whether a spell does something by itself, rather than only changing or drawing others. */
    private static boolean castable(SpellDef s) {
        return s.kind() != SpellKind.MODIFIER && s.kind() != SpellKind.MULTICAST;
    }

    private List<Emission> drawPayload(TriggerKind trigger, int count) {
        if (trigger == TriggerKind.NONE) {
            return List.of();
        }
        List<Emission> child = new ArrayList<>();
        draw(Math.max(1, count), true, new Mods[]{Mods.NONE}, child);
        return List.copyOf(child);
    }
}
