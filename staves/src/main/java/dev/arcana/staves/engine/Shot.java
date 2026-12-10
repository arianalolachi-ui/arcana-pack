package dev.arcana.staves.engine;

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
 *   <li>Each spell costs mana from the staff's own pool when it is drawn. A spell that cannot be
 *       afforded is skipped (it "fizzles") and the next spell is drawn in its place.</li>
 *   <li>The wait after a shot is the staff's cast delay plus every drawn spell's delay change,
 *       never below zero.</li>
 *   <li>Recharge changes from spells collect across the whole pass. When a shot runs the row out,
 *       the staff reloads: the wait is the larger of the cast delay and the recharge time (base plus
 *       collected changes), and the staff is back at the start. The larger-wins rule is an
 *       assumption, see docs/DESIGN.md.</li>
 * </ul>
 *
 * <p>Not implemented yet: wrap-around (a modifier or trigger at the very end of the row reaching
 * back to the start of the next pass). Such a spell currently does nothing extra.
 *
 * <p>No Minecraft types here, so it can be tested with plain Java.
 */
public final class Shot {

    private final List<SpellDef> deck;
    private int pos;
    private double mana;

    private int castDelay;
    private int rechargeAcc;
    private int fizzles;
    private final List<Emission> emissions = new ArrayList<>();

    private Shot(List<SpellDef> deck, int pos, double mana) {
        this.deck = deck;
        this.pos = pos;
        this.mana = mana;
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
            return new ShotResult(List.of(), 0, 0.0, mana, 0, false, WandState.START);
        }
        // A saved position past the end of the row (the row was edited) starts the pass over.
        WandState from = state.pos() >= 0 && state.pos() < deck.size() ? state : WandState.START;

        Shot shot = new Shot(List.copyOf(deck), from.pos(), Math.max(0.0, mana));
        shot.castDelay = stats.castDelayTicks();
        shot.rechargeAcc = from.rechargeAcc();
        shot.drawWith(Math.max(1, drawCount), new Mods[]{Mods.NONE}, shot.emissions);

        int delay = Math.max(0, shot.castDelay);
        boolean reloaded = shot.pos >= shot.deck.size();
        int wait;
        WandState next;
        if (reloaded) {
            wait = Math.max(delay, Math.max(0, stats.rechargeTicks() + shot.rechargeAcc));
            next = WandState.START;
        } else {
            wait = delay;
            next = new WandState(shot.pos, shot.rechargeAcc);
        }
        return new ShotResult(List.copyOf(shot.emissions), shot.fizzles, Math.max(0.0, mana) - shot.mana,
                shot.mana, wait, reloaded, next);
    }

    /**
     * Draws {@code n} spells, adding what they produce to {@code out}. A spell that cannot be afforded is
     * skipped and the next one is tried in its place. {@code mods} is a one-element holder so that a
     * modifier drawn here changes what later draws in the same shot see.
     */
    private void drawWith(int n, Mods[] mods, List<Emission> out) {
        for (int i = 0; i < n; i++) {
            while (pos < deck.size()) {
                SpellDef s = deck.get(pos++);
                if (s.manaCost() > mana) {
                    fizzles++;
                    continue;
                }
                play(s, mods, out);
                break;
            }
        }
    }

    private void play(SpellDef s, Mods[] mods, List<Emission> out) {
        mana -= s.manaCost();
        castDelay += s.castDelayDelta();
        rechargeAcc += s.rechargeDelta();
        switch (s.kind()) {
            case MODIFIER -> {
                mods[0] = s.modifier().apply(mods[0]);
                drawWith(1, mods, out);
            }
            case MULTICAST -> drawWith(s.draw(), mods, out);
            default -> {
                List<Emission> payload = drawPayload(s);
                out.add(new Emission(s, mods[0], payload));
            }
        }
    }

    private List<Emission> drawPayload(SpellDef s) {
        if (s.trigger() == TriggerKind.NONE) {
            return List.of();
        }
        List<Emission> child = new ArrayList<>();
        drawWith(Math.max(1, s.draw()), new Mods[]{Mods.NONE}, child);
        return List.copyOf(child);
    }
}
