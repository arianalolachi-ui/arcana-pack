package dev.arcana.bestiary.engine;

import java.util.ArrayList;
import java.util.List;

/** What a kill is worth and how that falls to the ground, after Noita (docs/DESIGN.md section 9). */
public final class GoldRules {

    /** Nuggets vanish after this long: 15 seconds. */
    public static final int LIFE_TICKS = 300;
    /** The smallest nugget; everything is worth a multiple of it. */
    public static final int SMALLEST = 10;
    /** What a trick kill pays, times the worth. */
    public static final int TRICK_FACTOR = 2;
    /** Every full 25 points of an enemy's health are worth one smallest nugget. */
    private static final double HEALTH_PER_NUGGET = 25.0;
    /** The first few always fall as small ones, so even a rich kill scatters. */
    private static final int SMALL_FIRST = 5;
    /** Above this many nuggets the sizes are used, biggest first. */
    private static final int[] SIZES = {200_000, 10_000, 1_000, 200, 50, SMALLEST};

    private GoldRules() {
    }

    /** Gold for killing something with this much health at most. */
    public static int worth(double maxHealth) {
        return SMALLEST * Math.max(1, (int) Math.floor(maxHealth / HEALTH_PER_NUGGET));
    }

    /** The nuggets that amount falls as. They add up to it, rounded down to a multiple of the smallest. */
    public static List<Integer> nuggets(int amount) {
        return nuggets(amount, false);
    }

    /** @param blood blood money: it doesn't fall as small ones first */
    public static List<Integer> nuggets(int amount, boolean blood) {
        List<Integer> out = new ArrayList<>();
        int left = amount;
        while (!blood && left >= SMALLEST && out.size() < SMALL_FIRST) {
            out.add(SMALLEST);
            left -= SMALLEST;
        }
        for (int size : SIZES) {
            while (left >= size) {
                out.add(size);
                left -= size;
            }
        }
        return out;
    }

    /** What a piece of blood money heals, in health points: a little more the bigger it is. */
    public static double bloodHeals(int amount) {
        return Math.min(20.0, 2.0 * Math.sqrt(amount / (double) SMALLEST));
    }

    /** A purse after gaining some. It never runs over. */
    public static int add(int purse, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("can't add " + amount + "; use spend");
        }
        return (int) Math.min(Integer.MAX_VALUE, (long) purse + amount);
    }

    public static boolean canPay(int purse, int price) {
        if (price < 0) {
            throw new IllegalArgumentException("a price can't be " + price);
        }
        return purse >= price;
    }
}
