package dev.arcana.perks.engine;

import java.util.List;
import java.util.Set;

/** The perks that bring creatures to your side or change your body, in numbers. */
public final class AllyRules {

    /** At most this many of each around at once, however many players and copies there are. */
    public static final int MOST_RATS = 12;
    public static final int MOST_SPROUTS = 8;
    public static final int RAT_TICKS = 270;
    public static final int SPROUT_TICKS = 1200;
    public static final double RAT_REVENGE_CHANCE = 1.0 / 3.0;
    public static final double GROWS_CHANCE = 0.5;
    /** Teeming Carcasses and Sprouting Dead work on enemies that die this near. */
    public static final double RANGE = 16.0;
    private static final int MOST_ROLLS = 6;

    /** Ooze Garden looks for ooze this near. */
    public static final double GARDEN_RADIUS = 2.0;
    public static final double GARDEN_CHANCE = 0.1;
    /** The ooze for a sprout comes from this far around it. */
    public static final double GARDEN_PATCH = 1.0;

    private static final int HELPERS = 2;
    public static final double HELPER_SIZE = 0.55;
    /** A helper has this many times its player's maximum health. */
    public static final double HELPER_HEALTH = 2.0;

    /** Restless Spores: while an enemy is this near, something happens every few ticks. */
    public static final double SPORE_RANGE = 6.5;
    public static final int SPORE_TICKS = 5;
    public static final int SPINES_FROM_POD = 14;
    public static final int POD_TICKS = 30;
    public static final double POD_RADIUS = 2.0;
    public static final double POD_DAMAGE = 60.0;
    /** Share of a pellet's damage. */
    public static final double SPINE_FACTOR = 0.6;

    /** Weaver's Company. */
    public static final int WEAVER_TICKS = 7;
    public static final double WEAVER_REACH = 1.4;
    public static final double WEAVER_SIGHT = 5.0;
    public static final double WEAVER_DAMAGE = 5.0;

    /** Many Legs and Long Legs. */
    public static final int LEG_STRIKE_TICKS = 10;
    private static final double LEG_REACH = 3.5;
    private static final double LEG_REACH_PER_COPY = 0.75;
    private static final double LEG_DAMAGE = 8.0;
    private static final double LEG_SPEED = 0.25;

    /** This many of one family change you for good (Noita keeps it to itself; so does the game). */
    private static final int FAMILY = 3;
    private static final double RAT_SPEED = 0.15;
    private static final double LEG_FAMILY_SPEED = 0.10;

    private static final List<Perk> RATS = List.of(Perks.VENGEFUL_VERMIN, Perks.TEEMING_CARCASSES,
            Perks.QUEASY_VERMIN);
    private static final List<Perk> SPROUTS = List.of(Perks.SPROUTING_DEAD, Perks.OOZE_GARDEN, Perks.RESTLESS_SPORES);
    private static final List<Perk> GHOSTS = List.of(Perks.COPYCAT_SPIRIT, Perks.FAMISHED_SPIRIT, Perks.RESTLESS_DEAD);
    private static final double GHOST_REFILL = 1.15;

    /** The small spirit that comes with a family of ghosts: how often it shoots, and how far it sees. */
    public static final int SMALL_SPIRIT_TICKS = 8;
    public static final double SMALL_SPIRIT_SIGHT = 20.0;
    /** Health its player must have lost for its first better shot; each further step takes twice as much. */
    private static final double SMALL_SPIRIT_STEP = 25.0;
    private static final int SHOT_KINDS = 3;

    private static final Set<String> KIND = Set.of(Perks.LAST_THREAD.id(), Perks.SECOND_WIND.id(), PerkRun.SPENT_WIND,
            Perks.COMMON_CAUSE.id(), Perks.QUIET_HEAVENS.id());
    private static final Set<String> CRUEL = Set.of(Perks.BURSTING_FOES.id(), Perks.RED_TIDE.id(), Perks.BLOOD_DRINKER.id(),
            Perks.SOWN_DISCORD.id());

    private AllyRules() {
    }

    /** How many rat perks a player has. */
    public static int rats(List<String> taken) {
        return RATS.stream().mapToInt(p -> PerkRun.count(taken, p)).sum();
    }

    /** How often the dice are rolled for one hit or one death. */
    public static int rolls(int perks) {
        return Math.min(MOST_ROLLS, 1 + perks);
    }

    /** How many different sprout perks a player has. */
    public static int sprouts(List<String> taken) {
        return (int) SPROUTS.stream().filter(p -> taken.contains(p.id())).count();
    }

    public static int mostHelpers(int copies) {
        return HELPERS + copies;
    }

    /** How many copies of the two leg perks. */
    public static int legPerks(List<String> taken) {
        return PerkRun.count(taken, Perks.MANY_LEGS) + PerkRun.count(taken, Perks.LONG_LEGS);
    }

    /** How many legs that makes: four, and two more per further copy. */
    public static int legs(int perks) {
        return perks == 0 ? 0 : 2 + 2 * perks;
    }

    public static double legReach(int perks) {
        return LEG_REACH + LEG_REACH_PER_COPY * (perks - 1);
    }

    public static double legDamage(int perks) {
        return LEG_DAMAGE * perks;
    }

    /** What legs (once), a family of rats or one of spiders add to walking speed, as a share of the normal one. */
    public static double speed(List<String> taken) {
        int legs = legPerks(taken);
        int spiders = Math.min(2, legs) + (taken.contains(Perks.WEAVERS_COMPANY.id()) ? 1 : 0);
        return (legs > 0 ? LEG_SPEED : 0.0) + (rats(taken) >= FAMILY ? RAT_SPEED : 0.0) + (spiders >= FAMILY ? LEG_FAMILY_SPEED : 0.0);
    }

    /** What share of an explosion gets through a family of sprouts. */
    static double explosion(List<String> taken) {
        return sprouts(taken) >= FAMILY ? 0.9 : 1.0;
    }

    /** Whether all three ghost perks are there: a small spirit joins, and flight comes back faster in the air. */
    public static boolean haunted(List<String> taken) {
        return GHOSTS.stream().allMatch(p -> taken.contains(p.id()));
    }

    /** How many times as fast flight comes back in the air. */
    public static double flightRefill(List<String> taken) {
        return haunted(taken) ? GHOST_REFILL : 1.0;
    }

    /** What the small spirit shoots: 0 is its plain shot, 1 to 3 are better ones. It gets angrier the more its player bleeds. */
    public static int smallShot(double healthLost) {
        int step = smallStep(healthLost);
        return step == 0 ? 0 : (step - 1) % SHOT_KINDS + 1;
    }

    /** How many at once: 1, then 3, then 6. */
    public static int smallShots(double healthLost) {
        int step = smallStep(healthLost);
        return step <= SHOT_KINDS ? 1 : step <= 2 * SHOT_KINDS ? 3 : 6;
    }

    private static int smallStep(double healthLost) {
        int step = 0;
        while (step < 3 * SHOT_KINDS && healthLost >= SMALL_SPIRIT_STEP * (1 << step)) {
            step++;
        }
        return step;
    }

    /** A family of rats gives a tail. */
    public static boolean hasTail(List<String> taken) {
        return rats(taken) >= FAMILY;
    }

    /** A family of sprouts gives a hat. */
    public static boolean hasHat(List<String> taken) {
        return sprouts(taken) >= FAMILY;
    }

    /** 1 for a light halo, -1 for a dark one, 0 for none. */
    public static int halo(List<String> taken) {
        int good = 0;
        for (String id : taken) {
            good += KIND.contains(id) ? 1 : CRUEL.contains(id) ? -1 : 0;
        }
        return good >= FAMILY ? 1 : good <= -FAMILY ? -1 : 0;
    }

    /** What share of fire gets through a halo of either kind. */
    public static double fire(List<String> taken) {
        return halo(taken) != 0 ? 0.9 : 1.0;
    }

    /**
     * What a shot of an untouched staff heals (First Impressions), in points: a lot at first, nothing after the seventh.
     *
     * @param shot 1 for its first
     */
    public static double firstShots(int shot, boolean shuffles) {
        return shot < 1 || shot > 7 ? 0.0 : Math.max(2.0, Math.round((shuffles ? 44.0 : 28.0) * Math.pow(0.58, shot - 1)));
    }
}
