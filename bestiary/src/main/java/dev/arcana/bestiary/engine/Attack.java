package dev.arcana.bestiary.engine;

import java.util.random.RandomGenerator;

/**
 * One thing an enemy can do to hurt someone. All times are in game ticks (20 per second) from the moment it starts;
 * distances are in blocks between the two bodies' centres.
 *
 * @param minRange      closest the target may be
 * @param maxRange      farthest the target may be when it starts; for {@link Kind#MELEE} also its reach when it lands
 * @param windupTicks   warning before it lands, leaps or fires
 * @param holdTicks     how long the enemy is busy with it, the wind-up included
 * @param cooldownTicks from one start to the next start of the same attack
 * @param damageMin     least damage of a blow or lunge (shots carry their own, see {@link EnemyShot})
 * @param damageMax     most damage of a blow or lunge
 * @param shot          what it fires, or null
 * @param shotsMin      fewest shots per volley
 * @param shotsMax      most shots per volley
 */
public record Attack(Kind kind, double minRange, double maxRange, int windupTicks, int holdTicks, int cooldownTicks,
                     double damageMin, double damageMax, EnemyShot shot, int shotsMin, int shotsMax) {

    public enum Kind {
        /** A blow at arm's length. */
        MELEE,
        /** A leap at the target that hurts on contact. */
        LUNGE,
        /** Fires or throws one or more {@link EnemyShot}s. */
        SHOOT
    }

    public Attack {
        if (minRange < 0 || maxRange <= minRange) {
            throw new IllegalArgumentException("bad range " + minRange + " to " + maxRange);
        }
        if (windupTicks < 1 || holdTicks <= windupTicks || cooldownTicks < holdTicks) {
            throw new IllegalArgumentException("need 1 <= windup < hold <= cooldown");
        }
        if (damageMin < 0 || damageMax < damageMin || shotsMin < 0 || shotsMax < shotsMin) {
            throw new IllegalArgumentException("bad damage or shot count");
        }
        if ((kind == Kind.SHOOT) != (shot != null) || (shot != null && shotsMin < 1)) {
            throw new IllegalArgumentException("a SHOOT attack, and only that, needs a shot");
        }
    }

    public static Attack melee(double reach, int windup, int hold, int cooldown, double damageMin, double damageMax) {
        return new Attack(Kind.MELEE, 0.0, reach, windup, hold, cooldown, damageMin, damageMax, null, 0, 0);
    }

    public static Attack lunge(double minRange, double maxRange, int windup, int hold, int cooldown, double damage) {
        return new Attack(Kind.LUNGE, minRange, maxRange, windup, hold, cooldown, damage, damage, null, 0, 0);
    }

    public static Attack shoot(EnemyShot shot, int shotsMin, int shotsMax, double minRange, double maxRange,
                               int windup, int hold, int cooldown) {
        return new Attack(Kind.SHOOT, minRange, maxRange, windup, hold, cooldown, 0.0, 0.0, shot, shotsMin, shotsMax);
    }

    public boolean inRange(double distance) {
        return distance >= minRange && distance <= maxRange;
    }

    /** Damage of one blow or lunge. */
    public double rollDamage(RandomGenerator random) {
        return damageMin + (damageMax - damageMin) * random.nextDouble();
    }

    /** How many shots one volley fires. */
    public int rollShots(RandomGenerator random) {
        return shotsMin + random.nextInt(shotsMax - shotsMin + 1);
    }
}
