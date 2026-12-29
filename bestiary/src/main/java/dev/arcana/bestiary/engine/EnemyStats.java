package dev.arcana.bestiary.engine;

import java.util.List;

/**
 * The numbers that make one enemy differ from another.
 *
 * @param maxHealth       points, on the same scale as staff damage and the player's 100
 * @param speed           walking speed, where 1 is a player's walk
 * @param resistances     how much of each kind of damage it takes
 * @param headMultiplier  damage factor for shots to the head (1 = the head is nothing special)
 * @param wetDamagePerSec damage it takes each second while wet (0 = water is harmless)
 * @param sightRange      how far it notices a target, in blocks
 * @param sightSlopeDeg   steepest angle above or below level at which it notices one (90 = straight up and down). It
 *                        sees all round: there is no sneaking up from behind
 * @param alertTicks      how long it stands alert between noticing a target and going for it
 * @param fleeChance      chance to run away each time someone hurts it
 * @param attacks         what it can do, best first: it uses the first one that is ready and in range
 */
public record EnemyStats(double maxHealth, double speed, Resistances resistances, double headMultiplier,
                         double wetDamagePerSec, double sightRange, double sightSlopeDeg, int alertTicks,
                         double fleeChance, List<Attack> attacks) {

    public EnemyStats {
        attacks = List.copyOf(attacks);
    }

    public Health fullHealth() {
        return Health.full(maxHealth);
    }

    /**
     * Whether it can see a target.
     *
     * @param distance  blocks to the target
     * @param slopeDeg  angle of the line to the target above (+) or below (-) level
     * @param clearLine no blocks in the way
     */
    public boolean canSee(double distance, double slopeDeg, boolean clearLine) {
        return clearLine && distance <= sightRange && Math.abs(slopeDeg) <= sightSlopeDeg;
    }

    /**
     * What a hit takes from it.
     *
     * @param amount before its resistances, in our points
     * @param head   the hit was a shot that struck its head
     */
    public double damageTaken(DamageType type, double amount, boolean head) {
        return amount > 0.0 ? amount * resistances.factor(type) * (head ? headMultiplier : 1.0) : 0.0;
    }
}
