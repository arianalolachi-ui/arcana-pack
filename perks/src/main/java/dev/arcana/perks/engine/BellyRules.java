package dev.arcana.perks.engine;

import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stomach;

import java.util.List;

/** The perks about eating and drinking, in numbers. Fullness goes from 0 to 1, health and damage are in the pack's points. */
public final class BellyRules {

    /** Full Belly: how full you are at least when you take it. */
    public static final double START = 0.75;
    /** Above this it adds damage, below {@link #STARVES} it takes health, and a bit earlier it warns. */
    static final double WELL_FED = 0.6;
    static final double STARVES = 0.25;
    static final double WARNS = 0.28;
    private static final double MOST_DAMAGE = 12.0;
    private static final double STARVING = 1.0 / 150.0;
    /** How many times faster you get hungry with it. */
    private static final double HUNGER = 1.6;

    /** Queasy Vermin: a sick player throws up this often, and each roll of the dice makes a rat with this chance. */
    public static final int BOUT_TICKS = 30;
    public static final double BOUT_CHANCE = 0.35;

    private BellyRules() {
    }

    /** Whether a player with these perks feels what they drank. */
    public static boolean feels(List<String> taken, Stomach.Effect effect) {
        return !taken.contains(Perks.CAST_IRON_GUT.id())
                && !(effect == Stomach.Effect.SICK && taken.contains(Perks.BLOOD_DRINKER.id()));
    }

    /** Whether it makes them any fuller. With Full Belly only food does, and blood never fills who lives on it. */
    public static boolean fills(List<String> taken, Material what) {
        if (what == Material.BLOOD && taken.contains(Perks.BLOOD_DRINKER.id())) {
            return false;
        }
        return !taken.contains(Perks.FULL_BELLY.id()) || what == Material.BLOOD || what == Material.SLIME;
    }

    public static double hunger(List<String> taken) {
        return taken.contains(Perks.FULL_BELLY.id()) ? HUNGER : 1.0;
    }

    /** Damage every projectile gets on top. */
    public static double damage(List<String> taken, double fullness) {
        return taken.contains(Perks.FULL_BELLY.id())
                ? MOST_DAMAGE * Math.clamp((fullness - WELL_FED) / (1.0 - WELL_FED), 0.0, 1.0) : 0.0;
    }

    /** Health lost in a second. It never kills. */
    public static double starving(double fullness, double health, double maximum) {
        double loss = maximum * STARVING;
        return fullness < STARVES && health > loss ? loss : 0.0;
    }

    public static boolean warns(double fullness) {
        return fullness < WARNS;
    }
}
