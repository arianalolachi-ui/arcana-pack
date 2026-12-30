package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Spells that work on the staff's row: requirements, copies, splits and the refresh ({@link RowEffect}).
 *
 * <p>Rules (from Noita's {@code gun_actions.lua}, written anew):
 * <ul>
 *   <li>A copied spell does all it normally does, for free: its delays count, and it draws what it would draw, unless
 *       the copier casts it without draws. It isn't "played", so a caster's rules per projectile don't count.</li>
 *   <li>Copying spells can copy each other, {@link #MAX_DEPTH} deep.</li>
 *   <li>A requirement that isn't met sets aside the spells up to and including the next ELSE or END_IF, or just the next
 *       spell if there is neither before another requirement. One that is met sets aside the ELSE part instead.</li>
 *   <li>A split casts the next spell several times, for free and as one of its uses, the first time without draws, and
 *       sets it aside. Splits in a row multiply.</li>
 *   <li>A refresh puts every spell back in the row, those of this shot included (which so keep their uses). The row can't
 *       wrap after that, and as it isn't empty the staff doesn't recharge.</li>
 * </ul>
 */
final class RowSpells {

    private static final int STEADY_TICKS = 30;
    private static final int MAX_DEPTH = 2;

    // Ours, tunable. Damage in half-hearts, health in points of 100.
    private static final double DAMAGE_STEP = 2.5;
    private static final double MANA_KEPT = 40.0;
    private static final double DAMAGE_PER_MANA = 0.15;
    private static final double HEALTH_NEEDED = 10.0;
    private static final double HEALTH_SHARE = 0.2;
    private static final double DAMAGE_PER_HEALTH = 0.13;
    private static final double HEALTH_PRICE = 4.0;
    private static final int GOLD_LEAST = 10;
    private static final int GOLD_MOST = 20_000;
    private static final double GOLD_SHARE = 0.05;

    private final Shot shot;
    private final Situation situation;

    RowSpells(Shot shot, Situation situation) {
        this.shot = shot;
        this.situation = situation;
    }

    /**
     * @param depth how many copying spells deep this is
     * @param split which spell of the row a split takes, counted from 1
     * @return how many spells a chain of splits has reached, 0 for anything else
     */
    int act(SpellDef s, Shot.State st, int depth, int split) {
        RowEffect effect = s.row();
        if (effect == RowEffect.COPY_SHOT) {
            for (SpellDef d : List.copyOf(shot.cards)) {
                if (d.row() != RowEffect.COPY_SHOT) {
                    copy(d, st, depth);
                }
            }
        }
        shot.affectShot(s, st);
        int delay = st.castDelay;
        int recharge = shot.rechargeAcc;
        switch (effect) {
            case IF_FOES -> require(situation.manyFoes());
            case IF_PROJECTILES -> require(situation.manyProjectiles());
            case IF_WOUNDED -> require(situation.wounded());
            case IF_OTHER_TIME -> {
                shot.alternate = !shot.alternate;
                require(shot.alternate);
            }
            case ELSE, END_IF, COPY_SHOT -> {
            }
            case COPY_FIRST -> copy(first(slots(shot.used), shot.cards, slots(shot.drawPile)), st, depth);
            case COPY_LAST -> copy(first(slots(shot.drawPile).reversed(), shot.cards.reversed()), st, depth);
            case COPY_NEXT_TWO -> slots(shot.drawPile).stream().limit(2).forEach(d -> copy(d, st, depth));
            case COPY_ALL -> copyAll(d -> d.row() != RowEffect.REFRESH, d -> d.row() == null || !d.row().copies(), st,
                    depth);
            case COPY_MODIFIERS, COPY_PROJECTILES, COPY_STANDING -> {
                Predicate<SpellDef> kind = switch (effect) {
                    case COPY_MODIFIERS -> RowSpells::isModifier;
                    case COPY_PROJECTILES -> d -> d.kind() == SpellKind.PROJECTILE;
                    default -> d -> d.kind() == SpellKind.AREA;
                };
                copyAll(kind, kind, st, depth);
                st.castDelay = delay;
                shot.rechargeAcc = recharge;
            }
            case COPY_BORROWED -> {
                List<SpellDef> from = situation.borrowed();
                if (!from.isEmpty() && shot.lucky()) {
                    copyWithoutDraws(from.get(shot.roll(from.size())), st, depth);
                }
            }
            case SPLIT_2, SPLIT_3, SPLIT_4, SPLIT_10 -> {
                return split(s, st, depth, split);
            }
            case REFRESH -> shot.refresh();
            case RANDOM_SPELL -> copyAny(d -> true, st, depth);
            case RANDOM_PROJECTILE -> copyAny(d -> d.kind() == SpellKind.PROJECTILE, st, depth);
            case RANDOM_STANDING -> copyAny(d -> d.kind() == SpellKind.AREA, st, depth);
            case RANDOM_MODIFIER -> copyAny(RowSpells::isModifier, st, depth);
            case COPY_RANDOM -> copyFromRow(1, st, depth);
            case COPY_RANDOM_THREE_TIMES -> copyFromRow(3, st, depth);
            case COPY_THREE_RANDOM -> {
                for (int i = 0; i < 3; i++) {
                    copyFromRow(1, st, depth);
                }
            }
            case MORE_OF_NEXT -> {
                moreOfNext(s.draw() - 1, st);
                Shot.changeMods(s, st);
            }
            case RANDOM_DAMAGE -> {
                if (shot.lucky()) {
                    // From -6 to 8 steps, and nothing at all more often than not.
                    int steps = (shot.roll(8) - 3) * shot.roll(3);
                    st.mods = st.mods.addDamage(steps * DAMAGE_STEP);
                }
            }
            case MANA_TO_DAMAGE -> {
                double given = Math.max(0.0, shot.mana - MANA_KEPT);
                st.mods = st.mods.addDamage(given * DAMAGE_PER_MANA);
                shot.mana -= given;
            }
            case HEALTH_TO_DAMAGE -> {
                if (shot.health >= HEALTH_NEEDED) {
                    st.mods = st.mods.addDamage(shot.health * DAMAGE_PER_HEALTH);
                    shot.health *= 1.0 - HEALTH_SHARE;
                }
            }
            case GOLD_TO_DAMAGE -> {
                if (shot.gold >= GOLD_LEAST) {
                    int price = Math.clamp((int) (shot.gold * GOLD_SHARE), GOLD_LEAST, GOLD_MOST);
                    st.mods = st.mods.addDamage(goldDamage(price));
                    shot.gold -= price;
                }
            }
            case STEADY -> {
                shot.rechargeAcc = STEADY_TICKS - shot.baseRecharge();
                st.mods = st.mods.addRecoil(-0.15);
            }
            case HEALTH_TO_MANA -> shot.health = Math.min(shot.health, Math.max(1.0, shot.health - HEALTH_PRICE));
        }
        if (effect.drawsOne()) {
            shot.draw(1, true, st);
        }
        return 0;
    }

    /** The more gold at once, the less each piece does: 0.12 for the first 100, 0.09 up to 300, then 0.06. */
    static double goldDamage(int gold) {
        return 0.12 * Math.min(gold, 100) + 0.09 * Math.clamp(gold - 100, 0, 200) + 0.06 * Math.max(0, gold - 300);
    }

    private static boolean isModifier(SpellDef d) {
        return d.kind() == SpellKind.MODIFIER && d.addedTrigger() == TriggerKind.NONE;
    }

    /** Copies any spell there is, whether the caster has ever seen it or not. */
    private void copyAny(Predicate<SpellDef> which, Shot.State st, int depth) {
        List<SpellDef> all = Spells.all().stream().filter(SpellDepth::turnsUp).filter(which).filter(d -> deeper(d, depth) >= 0).toList();
        if (shot.lucky() && !all.isEmpty()) {
            copy(all.get(shot.roll(all.size())), st, depth);
        }
    }

    /** Copies a random spell that is still to come or already used, {@code times} times for one of its uses. */
    private void copyFromRow(int times, Shot.State st, int depth) {
        List<Integer> slots = new ArrayList<>(shot.drawPile);
        slots.addAll(shot.used);
        slots.removeIf(slot -> shot.uses[slot] == 0 || deeper(shot.row.get(slot), depth) < 0);
        if (!shot.lucky() || slots.isEmpty()) {
            return;
        }
        int slot = slots.get(shot.roll(slots.size()));
        for (int i = 0; i < times; i++) {
            copy(shot.row.get(slot), st, depth);
        }
        shot.spendUse(slot);
    }

    /** The extra ones have no payload, even of a trigger spell. */
    private void moreOfNext(int extra, Shot.State st) {
        if (shot.drawPile.isEmpty()) {
            return;
        }
        int slot = shot.drawPile.peekFirst();
        SpellDef next = shot.row.get(slot);
        if (next.bolt() == null || shot.uses[slot] == 0) {
            return;
        }
        for (int i = 0; i < extra && shot.mana >= next.manaCost(); i++) {
            Shot.fire(next, TriggerKind.NONE, List.of(), st);
            shot.mana -= next.manaCost();
        }
    }

    private void require(boolean met) {
        int end = 0;
        int otherwise = 0;
        int i = 0;
        for (SpellDef d : slots(shot.drawPile)) {
            i++;
            if (d.row() == null) {
                continue;
            }
            if (d.row().isIf()) {
                end = 0;
                break;
            }
            if (d.row() == RowEffect.ELSE) {
                end = i;
                otherwise = i;
            } else if (d.row() == RowEffect.END_IF) {
                end = i;
                break;
            }
        }
        if (!met) {
            shot.setAside(otherwise > 0 ? otherwise : Math.max(1, end));
        } else if (otherwise > 0) {
            // The spells before the ELSE stay at the front.
            List<Integer> kept = new ArrayList<>();
            for (int k = 1; k < otherwise; k++) {
                kept.add(shot.drawPile.pollFirst());
            }
            shot.setAside((end > 0 ? end : Integer.MAX_VALUE) - otherwise + 1);
            kept.reversed().forEach(shot.drawPile::addFirst);
        }
    }

    private int split(SpellDef s, Shot.State st, int depth, int split) {
        RowEffect effect = s.row();
        int delay = st.castDelay;
        int recharge = shot.rechargeAcc;
        int reached = split;
        List<Integer> pile = List.copyOf(shot.drawPile);
        if (split <= pile.size()) {
            int slot = pile.get(split - 1);
            SpellDef d = shot.row.get(slot);
            int deeper = deeper(d, depth);
            if (deeper >= 0 && shot.uses[slot] != 0) {
                int times = split >= effect.onceFrom ? 1 : effect.times;
                for (int i = 0; i < times; i++) {
                    shot.noDraws = i == 0;
                    reached = Math.max(reached, shot.act(d, st, deeper, split + 1));
                    shot.noDraws = false;
                }
                shot.spendUse(slot);
                if (split == 1) {
                    st.castDelay = delay;
                    shot.rechargeAcc = recharge;
                    shot.setAside(reached);
                }
            }
        }
        Shot.changeMods(s, st);
        return reached;
    }

    /** Copies all spells, without draws: those already used, those of this shot, then those to come. */
    private void copyAll(Predicate<SpellDef> which, Predicate<SpellDef> whichOfShot, Shot.State st, int depth) {
        slots(shot.used).stream().filter(which).forEach(d -> copyWithoutDraws(d, st, depth));
        List.copyOf(shot.cards).stream().filter(whichOfShot).forEach(d -> copyWithoutDraws(d, st, depth));
        slots(shot.drawPile).stream().filter(which).forEach(d -> copyWithoutDraws(d, st, depth));
    }

    private void copyWithoutDraws(SpellDef d, Shot.State st, int depth) {
        shot.noDraws = true;
        copy(d, st, depth);
        shot.noDraws = false; // also if this copier was itself copied without draws (as in Noita)
    }

    private void copy(SpellDef d, Shot.State st, int depth) {
        int deeper = d == null ? -1 : deeper(d, depth);
        if (deeper >= 0) {
            shot.act(d, st, deeper, 1);
        }
    }

    /** The depth a copy of {@code d} works at, or -1 if that is too deep. */
    private static int deeper(SpellDef d, int depth) {
        return d.row() == null || !d.row().copies() ? depth : depth >= MAX_DEPTH ? -1 : depth + 1;
    }

    private List<SpellDef> slots(Iterable<Integer> slots) {
        List<SpellDef> out = new ArrayList<>();
        slots.forEach(i -> out.add(shot.row.get(i)));
        return out;
    }

    /** The first spell of the first list that isn't empty, or null. */
    @SafeVarargs
    private static SpellDef first(List<SpellDef>... lists) {
        for (List<SpellDef> list : lists) {
            if (!list.isEmpty()) {
                return list.getFirst();
            }
        }
        return null;
    }
}
