package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Makes the staffs found in the world, the way Noita makes its wands (docs/DESIGN.md section 9); every number is ours.
 *
 * <p>The depth level gives a <b>budget</b> of points. Quick recharge, short cast delay, tight spread, slots, casting in
 * order and several spells per cast all cost points, and a poor value gives points back. They are bought in a random
 * order, each with what the ones before it left, so staffs of the same depth are good at different things. What is left
 * at the end goes into more slots. Mana isn't bought: it grows with the level, and some staffs are slow chargers (a big
 * pool that fills slowly) or fast ones (the other way round). Then the slots are filled with spells of that depth.
 *
 * <p>Pure: the same seed, level and order give the same staff on every PC.
 */
public final class StaffGenerator {

    /** Deeper than this nothing gets better. */
    public static final int MAX_LEVEL = 7;

    private static final double RARE_CHANCE = 0.05, RARE_BUDGET = 60;
    private static final double SLOW_CHARGER = 0.2, FAST_CHARGER = 0.15;
    private static final double MIN_MANA = 40, MIN_CHARGE = 5;
    /** Casting in order costs this much, plus this much for every slot; bigger staffs than that never get to choose. */
    private static final double ORDER_COST = 12, ORDER_COST_PER_SLOT = 4;
    private static final int MOST_SLOTS_TO_ORDER = 10;
    private static final double SLOT_COST = 8, SLOT_COST_IN_ORDER = 13;
    private static final int FREE_SLOTS = 3, MIN_SLOTS = 2;
    /** What 2, 3, 4 and 5 spells per cast cost: a fixed part, and a part for every slot. */
    private static final double[][] MULTI_COST = {{4, 2}, {12, 3}, {28, 4}, {42, 6}};
    private static final double ALWAYS_CAST_CHANCE = 0.04, ALWAYS_CAST_MODIFIER = 0.85;

    private final Random random;
    private final int level;
    private double budget;

    private int recharge = 22, castDelay = 7, capacity = FREE_SLOTS, spellsPerCast = 1;
    private double spread = 6;
    private boolean inOrder;

    private StaffGenerator(long seed, int level) {
        this.level = Math.clamp(level, 1, MAX_LEVEL);
        this.random = new Random(WandState.nextSeed(WandState.nextSeed(seed) + this.level));
    }

    /** Points a staff of this level has, before the bit of luck and the rare ones' extra. */
    static double budget(int level) {
        return 24 + 11 * level + 0.9 * level * level;
    }

    /**
     * @param level   depth, 1 for the first layer
     * @param inOrder never a shuffle staff (some places in Noita only have those)
     */
    public static FoundStaff roll(long seed, int level, boolean inOrder) {
        return new StaffGenerator(seed, level).roll(inOrder);
    }

    private FoundStaff roll(boolean mustBeInOrder) {
        boolean rare = chance(RARE_CHANCE);
        budget = budget(level) + between(-4, 4) + (rare ? RARE_BUDGET : 0);
        // The deeper, the more often a staff is in order anyway.
        inOrder = mustBeInOrder || chance(0.1 + 0.05 * level);

        List<Runnable> first = new ArrayList<>(List.of(this::buyRecharge, this::buyCastDelay, this::buySpread));
        Collections.shuffle(first, random);
        first.forEach(Runnable::run);
        buySlots();
        List<Runnable> then = new ArrayList<>(List.of(this::buyOrder, this::buySpellsPerCast));
        Collections.shuffle(then, random);
        then.forEach(Runnable::run);
        double slotCost = inOrder ? SLOT_COST_IN_ORDER : SLOT_COST;
        capacity += (int) Math.max(0, budget / slotCost);
        capacity = Math.clamp(capacity, MIN_SLOTS, StaffStats.MAX_CAPACITY);
        if (recharge >= 25 && chance(0.5)) {
            spellsPerCast++; // a slow one makes up for it
        }
        spellsPerCast = Math.min(spellsPerCast, capacity);

        double charge = (4 + 9 * level) * between(0.7, 1.3);
        double mana = (10 + 50 * level) * between(0.7, 1.3);
        double charger = random.nextDouble();
        if (charger < SLOW_CHARGER) {
            charge /= 4;
            mana *= 2.5;
        } else if (charger < SLOW_CHARGER + FAST_CHARGER) {
            charge *= 4;
            mana /= 2.5;
        }
        StaffStats stats = new StaffStats(capacity, Math.round(Math.max(MIN_MANA, mana)),
                Math.round(Math.max(MIN_CHARGE, charge)), castDelay, recharge, spread, spellsPerCast, !inOrder,
                chance(0.05) ? between(1.2, 1.8) : between(0.85, 1.2));
        return new FoundStaff(look(stats), stats, spells(stats, rare), alwaysCast(rare), rare);
    }

    // ---- stats ----

    private void buyRecharge() {
        recharge = (int) buy(22, 0.7, usually(3, 40, 14));
    }

    private void buyCastDelay() {
        castDelay = (int) buy(7, 1.5, usually(0, 14, 4));
    }

    private void buySpread() {
        spread = buy(6, 1.2, usually(-4, 12, 2));
    }

    /** Pays for a stat that is better the lower it is; what can't be paid for is only lowered as far as the points go. */
    private double buy(int free, double costPerPoint, double wanted) {
        double value = Math.round(Math.max(wanted, Math.ceil(free - Math.max(0, budget) / costPerPoint)));
        budget -= (free - value) * costPerPoint;
        return value;
    }

    private void buySlots() {
        double most = Math.clamp(FREE_SLOTS + budget / SLOT_COST, MIN_SLOTS, StaffStats.MAX_CAPACITY);
        capacity = (int) Math.floor(between(MIN_SLOTS, most + 1 - 1.0e-9));
        budget -= (capacity - FREE_SLOTS) * SLOT_COST;
    }

    private void buyOrder() {
        double cost = ORDER_COST + ORDER_COST_PER_SLOT * capacity;
        if (!inOrder && capacity <= MOST_SLOTS_TO_ORDER && budget >= cost && chance(0.5)) {
            inOrder = true;
            budget -= cost;
        }
    }

    private void buySpellsPerCast() {
        int affordable = 1;
        while (affordable <= MULTI_COST.length && affordable < capacity && multiCost(affordable + 1) <= budget) {
            affordable++;
        }
        if (affordable > 1 && chance(0.35)) {
            spellsPerCast = 2 + random.nextInt(affordable - 1);
            budget -= multiCost(spellsPerCast);
        }
    }

    private double multiCost(int perCast) {
        double[] cost = MULTI_COST[perCast - 2];
        return cost[0] + cost[1] * capacity;
    }

    /** The staff model that suits these stats best. */
    static StaffTier look(StaffStats stats) {
        StaffTier best = StaffTier.APPRENTICE;
        double closest = Double.MAX_VALUE;
        for (StaffTier tier : StaffTier.values()) {
            StaffStats t = tier.stats();
            double d = square((stats.capacity() - t.capacity()) / 3.0)
                    + square(Math.log(stats.manaMax() / t.manaMax()))
                    + square(Math.log(stats.manaChargePerSec() / t.manaChargePerSec()) / 2)
                    + square((stats.rechargeTicks() - t.rechargeTicks()) / 30.0);
            if (d < closest) {
                closest = d;
                best = tier;
            }
        }
        return best;
    }

    // ---- spells ----

    private List<String> spells(StaffStats stats, boolean rare) {
        int count = Math.clamp((int) Math.round(stats.capacity() * between(rare ? 0.7 : 0.5, 1)), 1,
                Math.max(1, stats.capacity() - 1));
        SpellDef bolt = bolt(stats);
        List<String> row = new ArrayList<>();
        if (chance(0.5)) {
            // Put together with a plan: perhaps a multicast, mostly a modifier, then one kind of projectile.
            if (count > 2 && chance(0.4)) {
                row.add(pick(SpellKind.MULTICAST).id());
            }
            if (count > row.size() + 1 && chance(0.8)) {
                row.add(pick(SpellKind.MODIFIER).id());
            }
            while (row.size() < count) {
                row.add(bolt.id());
            }
            return row;
        }
        // Thrown together: projectiles, sometimes of several kinds, with other spells in between.
        double other = between(0.05, 0.45), change = 0.1 * level - 0.05;
        while (row.size() < count - 1) {
            if (chance(other)) {
                row.add(pick(chance(0.8) ? SpellKind.MODIFIER : SpellKind.MULTICAST).id());
            } else {
                row.add(bolt.id());
                bolt = chance(change) ? bolt(stats) : bolt;
            }
        }
        row.add(bolt.id()); // the last one is a projectile, so nothing before it is wasted
        return row;
    }

    private List<String> alwaysCast(boolean rare) {
        if (!rare && !chance(ALWAYS_CAST_CHANCE)) {
            return List.of();
        }
        boolean modifier = chance(ALWAYS_CAST_MODIFIER);
        // An added trigger would find nothing to add itself to: always-cast spells draw no others.
        return List.of(SpellDepth.pick(random::nextDouble, level, d -> !d.limited()
                && d.kind() == (modifier ? SpellKind.MODIFIER : SpellKind.PROJECTILE)
                && d.addedTrigger() == TriggerKind.NONE && d.trigger() == TriggerKind.NONE).id());
    }

    /** A projectile the staff has the mana for. */
    private SpellDef bolt(StaffStats stats) {
        return SpellDepth.pick(random::nextDouble, level,
                d -> d.kind() == SpellKind.PROJECTILE && d.manaCost() <= stats.manaMax());
    }

    private SpellDef pick(SpellKind kind) {
        return SpellDepth.pick(random::nextDouble, level, d -> d.kind() == kind);
    }

    // ---- chance ----

    private boolean chance(double p) {
        return random.nextDouble() < p;
    }

    private double between(double low, double high) {
        return low + random.nextDouble() * (high - low);
    }

    /** Anything from low to high, most often near {@code mostly} (a triangular distribution). */
    private double usually(double low, double high, double mostly) {
        double u = random.nextDouble(), turn = (mostly - low) / (high - low);
        return u < turn ? low + Math.sqrt(u * (high - low) * (mostly - low))
                : high - Math.sqrt((1 - u) * (high - low) * (high - mostly));
    }

    private static double square(double x) {
        return x * x;
    }
}
