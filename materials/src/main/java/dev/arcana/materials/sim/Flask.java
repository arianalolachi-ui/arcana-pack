package dev.arcana.materials.sim;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * What a flask holds: liquids, in eighths of a block, mixed as they come. As in Noita different liquids share a flask,
 * react with each other in there, and come out again in the proportion they are in. Never changes; every change makes a
 * new one.
 */
public record Flask(Map<Material, Integer> contents) {
    /** Ten blocks: Noita's flask holds a thousand of its pixels, and a block is about ten by ten of them. */
    public static final int CAPACITY = 80;
    public static final Flask EMPTY = new Flask(Map.of());
    /** Reactions in a flask are rolled this much more often than between blocks: everything touches everything. */
    private static final int STIRRED = 4;

    public Flask {
        EnumMap<Material, Integer> copy = new EnumMap<>(Material.class);
        int room = CAPACITY;
        for (Map.Entry<Material, Integer> e : contents.entrySet()) {
            int some = Math.min(room, e.getValue());
            if (some > 0 && e.getKey().kind() == Material.Kind.LIQUID) {
                copy.put(e.getKey(), some);
                room -= some;
            }
        }
        contents = java.util.Collections.unmodifiableMap(copy);
    }

    public static Flask of(Material liquid, int eighths) {
        return new Flask(Map.of(liquid, eighths));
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
        return CAPACITY - amount();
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
        return new Flask(now);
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
        if (contents.size() < 2) {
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

    private Flask turn(Material from, Material to) {
        Flask less = with(from, -1);
        return to.kind() == Material.Kind.LIQUID ? less.with(to, 1) : less;
    }
}
