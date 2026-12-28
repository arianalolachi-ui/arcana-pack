package dev.arcana.bestiary.engine;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Decides what one enemy does, one game tick at a time. It knows nothing about Minecraft: it is told what the enemy
 * senses and answers with where to go and when an attack starts and lands. The Minecraft side does the walking,
 * hitting and shooting.
 *
 * <pre>
 *   IDLE --sees a target--> NOTICE --alert time over--> CHASE --attack ready and in range--> ATTACK --done--> CHASE
 *   CHASE --target unseen for a while--> IDLE
 *   any state --hurt, and the flee roll comes up--> FLEE --time over--> CHASE or IDLE
 *   IDLE, NOTICE --hurt, no flee--> CHASE (it fights back, even against someone it had not seen)
 * </pre>
 *
 * <p>It looks for its target only every {@link #LOOK_EVERY} ticks, so line-of-sight checks stay cheap; see
 * {@link #willLook()}. All randomness comes from the generator it is given, so a run can be repeated exactly.
 */
public final class Brain {

    /** Ticks between two looks around. */
    public static final int LOOK_EVERY = 10;
    /** How long it keeps after a target it can no longer see. */
    public static final int MEMORY_TICKS = 100;
    /** Shortest and longest time it runs away. */
    public static final int FLEE_MIN_TICKS = 40;
    public static final int FLEE_MAX_TICKS = 80;

    public enum State {
        IDLE, NOTICE, CHASE, ATTACK, FLEE
    }

    public enum Move {
        STAY,
        /** Potter about near where it is. */
        WANDER,
        /** Go to the target. */
        TOWARD,
        /** Go to where the target was last seen, or to where the hit came from if it was never seen. */
        LAST_SEEN,
        /** Get away from the target. */
        AWAY
    }

    /**
     * What the enemy senses this tick.
     *
     * @param target    there is a living target at all; if not, the next three don't matter
     * @param distance  blocks to it, centre to centre
     * @param slopeDeg  angle of the line to it above or below level
     * @param clearLine no blocks in the way; only read on ticks when {@link #willLook()} was true
     * @param hurt      someone hurt the enemy since the last tick (not burning, poison or the like)
     */
    public record Senses(boolean target, double distance, double slopeDeg, boolean clearLine, boolean hurt) {

        /** Nobody around. */
        public static final Senses NOTHING = new Senses(false, 0.0, 0.0, false, false);
    }

    /**
     * What the enemy does this tick.
     *
     * @param state   the state it is in now
     * @param move    where it goes
     * @param noticed it has just become aware of a target (time for a sound)
     * @param windup  the attack it has just started, or null (time for the animation)
     * @param strike  the attack that lands, leaps or fires right now, or null
     * @param inReach for a strike: whether the target is still in range. A blow that is out of reach misses; a lunge or a
     *                shot goes off anyway
     */
    public record Action(State state, Move move, boolean noticed, Attack windup, Attack strike, boolean inReach) {
    }

    private final EnemyStats stats;
    private final RandomGenerator random;
    /** Ticks until each attack may start again, in the order of {@link EnemyStats#attacks()}. */
    private final int[] cooldowns;
    /** How far its blows reach, or 0 if it has none. */
    private final double reach;

    private State state = State.IDLE;
    /** Ticks left in NOTICE or FLEE. */
    private int timer;
    /** Ticks until the next look; 0 = this tick. */
    private int lookIn;
    private boolean sees;
    /** Ticks it will still remember a target it can't see. */
    private int memory;
    private Attack attack;
    /** Ticks since {@link #attack} started. */
    private int attackAge;

    public Brain(EnemyStats stats, RandomGenerator random) {
        this.stats = stats;
        this.random = random;
        this.cooldowns = new int[stats.attacks().size()];
        this.reach = stats.attacks().stream().filter(a -> a.kind() == Attack.Kind.MELEE)
                .mapToDouble(Attack::maxRange).max().orElse(0.0);
        // A group that spawns together should not do all its line-of-sight checks on the same tick.
        this.lookIn = random.nextInt(LOOK_EVERY);
    }

    public State state() {
        return state;
    }

    /** Whether the next {@link #tick} reads {@link Senses#clearLine()}, the one costly thing to work out. */
    public boolean willLook() {
        return lookIn == 0;
    }

    /** Advances one game tick. Call it once per tick while the enemy is alive. */
    public Action tick(Senses senses) {
        for (int i = 0; i < cooldowns.length; i++) {
            cooldowns[i] = Math.max(0, cooldowns[i] - 1);
        }
        look(senses);
        boolean noticed = false;
        if (senses.hurt()) {
            noticed = hurt() && senses.target();
        }
        switch (state) {
            case IDLE -> {
                if (sees) {
                    noticed = true;
                    state = stats.alertTicks() > 0 ? State.NOTICE : State.CHASE;
                    timer = stats.alertTicks();
                }
            }
            case NOTICE -> {
                if (--timer <= 0) {
                    state = State.CHASE;
                }
            }
            case FLEE -> {
                if (--timer <= 0) {
                    state = sees ? State.CHASE : State.IDLE;
                }
            }
            case CHASE, ATTACK -> {
                // Handled below, so that an attack can start on the very tick the chase does.
            }
        }

        if (state == State.ATTACK) {
            attackAge++;
            if (attackAge >= attack.holdTicks()) {
                attack = null;
                state = State.CHASE;
            } else {
                boolean lands = attackAge == attack.windupTicks();
                return new Action(state, Move.STAY, noticed, null, lands ? attack : null,
                        lands && senses.target() && attack.inRange(senses.distance()));
            }
        }
        if (state == State.CHASE) {
            if (memory <= 0) {
                state = State.IDLE;
            } else if (sees && startAttack(senses.distance())) {
                return new Action(state, Move.STAY, noticed, attack, null, false);
            }
        }
        return new Action(state, move(senses), noticed, null, null, false);
    }

    private void look(Senses senses) {
        if (!senses.target()) {
            // Gone or dead: nothing to remember.
            sees = false;
            memory = 0;
        }
        if (lookIn == 0) {
            sees = senses.target() && stats.canSee(senses.distance(), senses.slopeDeg(), senses.clearLine());
            lookIn = LOOK_EVERY;
        }
        lookIn--;
        memory = sees ? MEMORY_TICKS : Math.max(0, memory - 1);
    }

    /** Someone hurt it: run, or fight back. Returns whether this is how it became aware of them. */
    private boolean hurt() {
        boolean unaware = state == State.IDLE;
        if (random.nextDouble() < stats.fleeChance()) {
            state = State.FLEE;
            timer = random.nextInt(FLEE_MIN_TICKS, FLEE_MAX_TICKS + 1);
            attack = null; // an attack it was winding up is lost, but its cooldown keeps running
        } else if (state == State.IDLE || state == State.NOTICE) {
            state = State.CHASE;
            memory = Math.max(memory, MEMORY_TICKS);
        }
        return unaware;
    }

    /** Starts the first attack that is ready and in range, if there is one. */
    private boolean startAttack(double distance) {
        List<Attack> attacks = stats.attacks();
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] == 0 && attacks.get(i).inRange(distance)) {
                attack = attacks.get(i);
                attackAge = 0;
                cooldowns[i] = attack.cooldownTicks();
                state = State.ATTACK;
                return true;
            }
        }
        return false;
    }

    private Move move(Senses senses) {
        return switch (state) {
            case IDLE -> Move.WANDER;
            case NOTICE, ATTACK -> Move.STAY;
            case FLEE -> Move.AWAY;
            // Close enough to hit: hold still until the next blow. Otherwise keep coming, shooters too.
            case CHASE -> !sees ? Move.LAST_SEEN : senses.distance() <= reach ? Move.STAY : Move.TOWARD;
        };
    }
}
