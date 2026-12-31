package dev.arcana.materials.sim;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * What a flask holds, or a pouch. A flask: liquids, in eighths of a block, mixed as they come. As in Noita different liquids share a flask,
 * react with each other in there, and come out again in the proportion they are in. Never changes; every change makes a
 * new one. A pouch holds powders the same way, only half as much again, whole blocks at a time, and nothing reacts in it.
 *
 * @param pouch whether it is for powders and not for liquids
 */
public record Flask(boolean pouch, Map<Material, Integer> contents) {
    /** Ten blocks: Noita's flask holds a thousand of its pixels, and a block is about ten by ten of them. */
    public static final int CAPACITY = 80;
    public static final int POUCH_CAPACITY = 120;
    /** What is in a pouch one finds. */
    public static final int POUCH_FOUND = 80;
    public static final Flask EMPTY = new Flask(Map.of());
    public static final Flask EMPTY_POUCH = new Flask(true, Map.of());
    /** Reactions in a flask are rolled this much more often than between blocks: everything touches everything. */
    private static final int STIRRED = 4;

    public Flask {
        EnumMap<Material, Integer> copy = new EnumMap<>(Material.class);
        int room = pouch ? POUCH_CAPACITY : CAPACITY;
        for (Map.Entry<Material, Integer> e : contents.entrySet()) {
            int some = Math.min(room, e.getValue());
            if (some > 0 && takes(pouch, e.getKey())) {
                copy.put(e.getKey(), some);
                room -= some;
            }
        }
        contents = java.util.Collections.unmodifiableMap(copy);
    }

    public Flask(Map<Material, Integer> contents) {
        this(false, contents);
    }

    /** A flask of a liquid, or a pouch of a powder. */
    public static Flask of(Material m, int eighths) {
        return new Flask(m.kind() == Material.Kind.POWDER, Map.of(m, eighths));
    }

    private static boolean takes(boolean pouch, Material m) {
        return m.kind() == (pouch ? Material.Kind.POWDER : Material.Kind.LIQUID);
    }

    /** Whether this goes in at all. */
    public boolean takes(Material m) {
        return takes(pouch, m);
    }

    public int capacity() {
        return pouch ? POUCH_CAPACITY : CAPACITY;
    }

    public int amount() {
        int n = 0;
        for (int some : contents.values()) {
            n += some;
        }
        return n;
    }

    public int amount(Material m) {
        return contents.getOrDefault(m, 0);
    }

    public int room() {
        return capacity() - amount();
    }

    public boolean isEmpty() {
        return contents.isEmpty();
    }

    /** What there is most of, or null. */
    public Material most() {
        Material most = null;
        for (Map.Entry<Material, Integer> e : contents.entrySet()) {
            if (most == null || e.getValue() > amount(most)) {
                most = e.getKey();
            }
        }
        return most;
    }

    /** With more, or with less if {@code eighths} is below 0. More than there is room for is lost. */
    public Flask with(Material m, int eighths) {
        EnumMap<Material, Integer> now = new EnumMap<>(Material.class);
        now.putAll(contents);
        now.put(m, Math.max(0, amount(m) + (eighths > 0 ? Math.min(eighths, room()) : eighths)));
        return new Flask(pouch, now);
    }

    /**
     * What comes out next: each liquid as often as its share of the whole.
     *
     * @param dice gives a number from 0 up to but not including its argument
     */
    public Material next(IntUnaryOperator dice) {
        int all = amount();
        if (all == 0) {
            return null;
        }
        int n = dice.applyAsInt(all);
        for (Map.Entry<Material, Integer> e : contents.entrySet()) {
            n -= e.getValue();
            if (n < 0) {
                return e.getKey();
            }
        }
        throw new IllegalStateException("dice out of range");
    }

    /**
     * One round of reactions between the liquids inside, an eighth of a block of each at most. What isn't a liquid
     * afterwards goes up in smoke.
     *
     * @return this if nothing happened
     */
    public Flask react(IntUnaryOperator dice) {
        if (pouch || contents.size() < 2) {
            return this;
        }
        Flask now = this;
        for (Material a : contents.keySet()) {
            for (Material b : contents.keySet()) {
                Reaction r = a == b ? null : Reaction.of(a.id(), b.id());
                if (r == null || now.amount(a) == 0 || now.amount(b) == 0 || dice.applyAsInt(1024) >= r.chance() * STIRRED) {
                    continue;
                }
                if (r.activeTo() != a) {
                    now = now.turn(a, r.activeTo());
                }
                if (r.otherTo() != b) {
                    now = now.turn(b, r.otherTo());
                }
            }
        }
        return now;
    }

    // ------------------------------------------------------------------ what one finds

    private static final List<Material> PLAIN = List.of(Material.LAVA, Material.WATER, Material.BLOOD, Material.SPIRITS,
            Material.OIL, Material.SLIME, Material.ACID, Material.SLUDGE);
    private static final List<Material> MAGIC = List.of(Material.BLINK, Material.RAGE, Material.CHARM, Material.VEIL,
            Material.MUDDLE, Material.HASTE, Material.LIFT, Material.WARD, Material.MANA);
    private static final List<Material> POWDERS = List.of(Material.SAND, Material.LOOSE_EARTH, Material.SNOW,
            Material.COAL, Material.GUNPOWDER);
    private static final List<Material> RARE_POWDERS = List.of(Material.COPPER, Material.PURE);
    private static final int MAGIC_PERCENT = 75;
    /** Out of 100,000: once in a great many runs. */
    private static final int MENDS = 50;
    private static final int WEAKENS = 300;

    /** What a flask lying about is full of. As in Noita three in four are magic, each kind as often as the others. */
    public static Material found(IntUnaryOperator dice) {
        if (dice.applyAsInt(100) >= MAGIC_PERCENT) {
            return PLAIN.get(dice.applyAsInt(PLAIN.size()));
        }
        int luck = dice.applyAsInt(100_000);
        return luck < MENDS ? Material.MEND : luck < MENDS + WEAKENS ? Material.WEAK
                : MAGIC.get(dice.applyAsInt(MAGIC.size()));
    }

    /** Whether what lies there is a pouch instead: five for every sixty-five flasks. */
    public static boolean foundPouch(IntUnaryOperator dice) {
        return dice.applyAsInt(70) < 5;
    }

    /** What is in it: Noita's odds too, but we have only two of its seven rarer powders. */
    public static Material foundPowder(IntUnaryOperator dice) {
        List<Material> of = dice.applyAsInt(100) < MAGIC_PERCENT ? RARE_POWDERS : POWDERS;
        return of.get(dice.applyAsInt(of.size()));
    }

    private Flask turn(Material from, Material to) {
        Flask less = with(from, -1);
        return to.kind() == Material.Kind.LIQUID ? less.with(to, 1) : less;
    }
}
