package dev.arcana.perks.engine;

import java.util.List;

/**
 * What perks do to a player's health and to the damage they take. Numbers are in the pack's points, of which a player
 * without perks has 100 (docs/DESIGN.md section 3b).
 */
public final class PerkBody {

    /** What each Stout Heart adds, as a share of the maximum the player has when they take it. */
    public static final double HEART_GAIN = 0.5;
    /** Brittle Fury: nothing raises the maximum past this. */
    public static final double BRITTLE_MAX = 50.0;
    /** What Second Wind wakes you up with. */
    public static final double SECOND_WIND_HEALTH = 100.0;
    /** What Last Thread leaves; it only works from above this. */
    public static final double LAST_THREAD_HEALTH = 1.0;

    private static final double NEARLY_DEAD_POINTS = 25.0;
    private static final double NEARLY_DEAD_SHARE = 0.25;
    private static final double RAY_LENGTH = 6.0;
    private static final double RAY_LENGTH_PER_COPY = 1.5;
    private static final double RAY_DAMAGE = 6.0;
    private static final double RAY_DAMAGE_PER_COPY = 1.0;

    private static final double RISE_PER_COPY = 1.6;
    private static final double GRAVITY_PER_COPY = 1.4;
    private static final double GRAVITY_MAX = 1.7;
    private static final double FUME_GRAVITY = 0.75;
    private static final double WAKE_DAMAGE = 4.0;
    /** What Battle Lift gives back for an enemy, in seconds of flight. */
    public static final double LIFT_SECONDS = 1.0;

    private PerkBody() {
    }

    /** A player's maximum after their perks. */
    public static double maximum(double max, List<String> taken) {
        double left = max * MatterRules.drinkerMaximum(taken);
        return taken.contains(Perks.BRITTLE_FURY.id()) ? Math.min(left, BRITTLE_MAX) : left;
    }

    /** Fewer than 25 points or less than a quarter of the maximum: when Desperate Power works. */
    public static boolean nearlyDead(double health, double max) {
        return health < NEARLY_DEAD_POINTS || health < max * NEARLY_DEAD_SHARE;
    }

    /** What share of a hit gets through a player's perks (above 1: it hurts more). */
    public static double damageTaken(List<String> taken, boolean projectile, boolean explosion) {
        double share = taken.contains(Perks.STARTLED_BLINK.id()) ? 0.8 : 1.0;
        if (projectile) {
            share *= Math.pow(1.25, PerkRun.count(taken, Perks.ECHOING_SPELLS) + PerkRun.count(taken, Perks.WARDING_AURA));
            share *= Math.pow(0.75, PerkRun.count(taken, Perks.LASHING_GRUDGE) + PerkRun.count(taken, Perks.OOZE_VEINS));
        }
        if (projectile || explosion) {
            share *= Math.pow(1.33, PerkRun.count(taken, Perks.SLIPSTREAM));
            share *= Math.pow(0.8, PerkRun.count(taken, Perks.RETURN_TO_SENDER));
        }
        if (explosion) {
            share *= AllyRules.explosion(taken);
            share *= Math.pow(0.75, PerkRun.count(taken, Perks.SHORT_FUSE));
        }
        return share;
    }

    /** Whether Last Thread catches a killing blow. */
    public static boolean threadHolds(List<String> taken, double healthBefore) {
        return healthBefore > LAST_THREAD_HEALTH && taken.contains(Perks.LAST_THREAD.id());
    }

    /** How many times as long a player can fly: every Long Flight doubles it (3, 6, 12 seconds, as in Noita). */
    public static double flightTime(List<String> taken) {
        return Math.pow(2.0, PerkRun.count(taken, Perks.LONG_FLIGHT));
    }

    /** How many times as fast a player rises. */
    public static double flightSpeed(List<String> taken) {
        return Math.pow(RISE_PER_COPY, PerkRun.count(taken, Perks.HASTY_FLIGHT));
    }

    /** How many times as heavy a player falls: the price of Hasty Flight, up to a limit. Fume Veins make them lighter. */
    public static double gravity(List<String> taken) {
        return Math.min(GRAVITY_MAX, Math.pow(GRAVITY_PER_COPY, PerkRun.count(taken, Perks.HASTY_FLIGHT)))
                * (taken.contains(Perks.FUME_VEINS.id()) ? FUME_GRAVITY : 1.0);
    }

    /** What touching one spark of Stinging Wake does. */
    public static double wakeDamage(int copies) {
        return WAKE_DAMAGE * copies;
    }

    /** How far Searing Ray reaches, in blocks. */
    public static double rayLength(int copies) {
        return RAY_LENGTH + RAY_LENGTH_PER_COPY * (copies - 1);
    }

    /** What each burn of Searing Ray does. */
    public static double rayDamage(int copies) {
        return RAY_DAMAGE + RAY_DAMAGE_PER_COPY * (copies - 1);
    }
}
