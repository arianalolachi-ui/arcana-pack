package dev.arcana.perks.engine;

import java.util.List;

/** The perks about materials, in numbers. Lengths are in blocks, times in ticks, health in the pack's points. */
public final class MatterRules {

    /** How often the fields around a player do their work, and the most blocks each may change then. */
    public static final int FIELD_TICKS = 3;
    public static final int MOST_CHANGES = 48;

    /** Frost Step freezes liquids this near, and puts out flames a bit further away. */
    public static final double FROST_RADIUS = 2.4;
    public static final double DOUSE_RADIUS = 3.2;
    public static final double DUST_RADIUS = 1.8;
    public static final double DUST_CHANCE = 0.5;
    public static final double KINDLE_RADIUS = 4.8;
    public static final double KINDLE_CHANCE = 0.4;

    /** Storm Within: how often it gives off a charge, and how near something that conducts has to be. */
    public static final int STORM_TICKS = 11;
    public static final double STORM_RADIUS = 2.4;

    /** Liquids fill a block by eighths (materials, {@code Cells}). */
    private static final int FULL = 8;

    /** Blood Drinker: how often a gulp comes, and the most it takes, in eighths of a block. */
    public static final int GULP_TICKS = 8;
    public static final int GULP = FULL;
    private static final double BLOCK_HEALS = 6.0;
    private static final double DRINKER_MAX = 0.75;

    /** Harvest: how near an enemy has to die, how long the rush lasts, and how much faster mana comes then. */
    public static final double HARVEST_RANGE = 24.0;
    public static final int HARVEST_TICKS = 100;
    public static final int HARVEST_EVERY = 10;
    public static final double HARVEST_SPEED = 3.0;

    private static final double SPOTLESS = 0.5;
    private static final double VEINS_BLEED = 3.0;
    private static final double RED_TIDE = 5.0;

    private MatterRules() {
    }

    /** What share of any damage gets through Spotless Guard while no stain does anything. */
    public static double spotless(List<String> taken) {
        return Math.pow(SPOTLESS, PerkRun.count(taken, Perks.SPOTLESS_GUARD));
    }

    /** The perk that decides what a player bleeds: the last one taken. Null for blood. */
    public static Perk veins(List<String> taken) {
        for (String id : taken.reversed()) {
            for (Perk p : List.of(Perks.OOZE_VEINS, Perks.OIL_VEINS, Perks.FUME_VEINS)) {
                if (p.id().equals(id)) {
                    return p;
                }
            }
        }
        return null;
    }

    /** How many times the usual amount comes out of a wound. */
    public static double bleeds(boolean changedVeins, int redTides) {
        return (changedVeins ? VEINS_BLEED : 1.0) * Math.pow(RED_TIDE, Math.min(redTides, 3));
    }

    /** Health for this many eighths of a block of blood. */
    public static double bloodHeals(int eighths) {
        return BLOCK_HEALS * eighths / FULL;
    }

    /** Whether so much liquid sets as a whole block. Solids come in no less, so it is rounded: thinner films are gone. */
    public static boolean sets(int eighths) {
        return eighths * 2 >= FULL;
    }

    /** What Blood Drinker leaves of the maximum health. */
    static double drinkerMaximum(List<String> taken) {
        return taken.contains(Perks.BLOOD_DRINKER.id()) ? DRINKER_MAX : 1.0;
    }

    /** Mana a staff gets on top each time Harvest does its work. */
    public static double harvest(double chargePerSecond) {
        return chargePerSecond * HARVEST_SPEED * HARVEST_EVERY / 20.0;
    }
}
