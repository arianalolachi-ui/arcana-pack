package dev.arcana.bestiary.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * What the Deepwright does next. One attack after another, picked at random: rings of orbs from behind its shield, a fountain
 * of fire, a helper, or just coming closer. Whoever gets too near is answered with a blow; whoever runs is followed. Near its
 * end it knows only one more thing to do. Times are in ticks. No Minecraft types.
 */
public final class BossMind {

    public enum Move {
        /** After its target, unhurried. */
        FOLLOW,
        /** Straight at it. */
        CHASE,
        /** Back to the middle of its hall, for what it needs room for. */
        HOME,
        /** Off to one side, away from the blow it left behind. */
        DODGE
    }

    public enum Act {
        /** A ring of {@code count} orbs, turned by {@code turn} degrees. */
        RING,
        /** {@code count} orbs anywhere, faster. */
        SPRAY,
        /** One helper. */
        HELPER,
        /** {@code count} lumps of fire thrown up around it. */
        FOUNTAIN,
        /** One spark that finds its way. */
        SEEKER,
        /** Where it is now, a moment later, all breaks loose. */
        SLAM,
        /** Burning and poisonous liquids around it go. */
        CLEANSE,
        /** Its shutters fly off. Once. */
        RAGE
    }

    public record Order(Act act, int count, double turn) {
    }

    /**
     * @param distance to its target, middle to middle
     * @param helpers  how many of them are around
     */
    public record Senses(double distance, double health, double fullHealth, int helpers) {
    }

    /** What it is busy with. */
    public enum Phase {
        FOLLOW, RINGS, HELPER, FOUNTAIN, SEEKERS, SLAM, CHASE, CLEANSE, RAGE
    }

    private static final int EYE_OPENS = 18;
    private static final int EYE_CLOSES = 17;
    private static final int TO_HOME = 17;
    private static final int RING_EVERY = 4;
    private static final int RINGS = 10;
    /** After so many it clears up, whatever comes. */
    private static final int CLEANSE_AFTER = 6;

    private record Step(int ticks, Runnable start) {
    }

    private final int strength;
    private final Deque<Step> steps = new ArrayDeque<>();
    private List<Order> orders = new ArrayList<>();
    private Phase phase;
    private Phase wanted;
    private int repeats;
    private int sinceCleanse;
    private int wait;
    private int helpers;
    private Move move = Move.FOLLOW;
    private boolean eyeOpen;
    /** As above, at the end of what is planned. */
    private boolean eyeWillBeOpen;
    private boolean shielded;
    private boolean raging;
    private boolean digging;

    public BossMind(int strength) {
        this.strength = Math.max(0, strength);
    }

    /** One that goes on where a saved one was. */
    public BossMind(int strength, boolean raging, boolean digging) {
        this(strength);
        this.raging = raging;
        this.eyeOpen = this.eyeWillBeOpen = raging;
        this.digging = digging;
    }

    public Move move() {
        return move == Move.HOME && digging ? Move.FOLLOW : move;
    }

    /** Whether its shutters are open: it is about to do something. */
    public boolean eyeOpen() {
        return eyeOpen;
    }

    public boolean shielded() {
        return shielded;
    }

    /** The last tenth. */
    public boolean raging() {
        return raging;
    }

    /** Whether it has left its hall for good and goes through rock. */
    public boolean digging() {
        return digging;
    }

    /** Its shield burst. It gets a new one with its next attack. */
    public void shieldBurst() {
        shielded = false;
    }

    /** Drops what it is doing and does this next, for tests and pictures. */
    public void insist(Phase wanted) {
        this.wanted = wanted;
        eyeWillBeOpen = eyeOpen;
        steps.clear();
        wait = 0;
    }

    public List<Order> tick(Senses s, RandomGenerator dice) {
        orders = new ArrayList<>();
        helpers = s.helpers;
        if (!raging && s.health <= BossRules.ragesAt(s.fullHealth)) {
            raging = true;
            eyeOpen = eyeWillBeOpen = true;
            shielded = false;
            steps.clear();
            wait = 0;
            repeats = 0;
            order(Act.RAGE, 1, 0);
        }
        if (wait > 0) {
            wait--;
            return orders;
        }
        while (wait == 0) {
            if (steps.isEmpty()) {
                next(s, dice);
            }
            Step step = steps.poll();
            step.start.run();
            wait = step.ticks;
        }
        wait--;
        return orders;
    }

    private void next(Senses s, RandomGenerator dice) {
        shielded = false;
        if (s.distance > BossRules.GONE) {
            digging = true;
        }
        if (wanted != null) {
            phase = wanted;
            wanted = null;
            repeats = 0;
        } else if (s.distance >= BossRules.FAR) {
            phase = Phase.CHASE;
            repeats = 0;
        } else if (s.distance < BossRules.CLOSE && !raging) {
            phase = Phase.SLAM;
            repeats = 0;
        } else if (repeats > 0) {
            repeats--;
        } else if (sinceCleanse >= CLEANSE_AFTER) {
            sinceCleanse = 0;
            phase = Phase.CLEANSE;
        } else {
            sinceCleanse++;
            List<Phase> choices = new ArrayList<>(List.of(Phase.FOLLOW, Phase.RINGS, Phase.HELPER, Phase.FOUNTAIN));
            if (strength >= 2) {
                choices.add(Phase.SEEKERS);
            }
            phase = raging ? Phase.RAGE : choices.get(dice.nextInt(choices.size()));
            repeats = phase == Phase.RINGS ? 1 : phase == Phase.FOUNTAIN ? 2 : 0;
        }
        plan(dice);
    }

    private void plan(RandomGenerator dice) {
        switch (phase) {
            case FOLLOW -> {
                closeEye();
                go(Move.FOLLOW, 20);
            }
            case CHASE -> {
                closeEye();
                go(Move.CHASE, 53);
            }
            case RINGS -> {
                go(Move.HOME, TO_HOME);
                step(3, () -> shielded = true);
                openEye();
                double from = dice.nextDouble() * 360.0;
                double turn = 25.0 * (dice.nextDouble() * 2.0 - 1.0);
                int orbs = 6 + strength - repeats;
                for (int i = 0; i < RINGS + strength / 3; i++) {
                    double at = from + i * turn;
                    step(RING_EVERY, () -> order(Act.RING, orbs, at));
                }
                closeEye();
                step(20, () -> shielded = false);
                go(Move.FOLLOW, 0);
            }
            case HELPER -> {
                go(Move.FOLLOW, 0);
                int wanted = Math.min(1 + strength / 2, BossRules.helpers(strength) - helpers);
                if (wanted > 0) {
                    openEye();
                }
                for (int i = 0; i < wanted; i++) {
                    step(10, () -> order(Act.HELPER, 1, 0));
                }
                closeEye();
                step(1, () -> { });
            }
            case FOUNTAIN -> {
                go(Move.HOME, TO_HOME);
                step(3, () -> shielded = true);
                openEye();
                int lumps = 10 + strength - repeats * 2;
                step(2, () -> order(Act.FOUNTAIN, lumps, 0));
                closeEye();
                step(13, () -> { });
                go(Move.FOLLOW, 0);
            }
            case SEEKERS -> {
                openEye();
                for (int i = 0; i < 4 + strength / 2; i++) {
                    step(7, () -> order(Act.SEEKER, 1, 0));
                }
                closeEye();
            }
            case SLAM -> {
                openEye();
                step(0, () -> order(Act.SLAM, ringOfSlam(), 0));
                go(Move.DODGE, 17);
                closeEye();
                go(Move.FOLLOW, 1);
            }
            case CLEANSE -> {
                go(Move.FOLLOW, 8);
                step(1, () -> order(Act.CLEANSE, 1, 0));
            }
            case RAGE -> {
                go(Move.CHASE, 20);
                for (int i = 0; i < 12 + strength / 3; i++) {
                    step(RING_EVERY, () -> order(Act.SPRAY, 4 + strength, 0));
                }
                step(7, () -> { });
                step(20, () -> order(Act.SLAM, ringOfSlam(), 0));
                go(Move.FOLLOW, 0);
            }
        }
    }

    private int ringOfSlam() {
        return 8 + strength / 2 * 2;
    }

    private void go(Move where, int ticks) {
        step(ticks, () -> move = where);
    }

    /** Opening and closing take a moment, but only if there is something to do. */
    private void openEye() {
        if (!eyeWillBeOpen) {
            step(EYE_OPENS, () -> eyeOpen = true);
            eyeWillBeOpen = true;
        }
    }

    /** It stays open while there is more of the same to come. */
    private void closeEye() {
        if (eyeWillBeOpen && repeats == 0 && !raging) {
            step(EYE_CLOSES, () -> eyeOpen = false);
            eyeWillBeOpen = false;
        }
    }

    private void step(int ticks, Runnable start) {
        steps.add(new Step(ticks, start));
    }

    private void order(Act act, int count, double turn) {
        orders.add(new Order(act, count, turn));
    }
}
