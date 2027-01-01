package dev.arcana.bestiary.engine;

import dev.arcana.bestiary.engine.Brain.Action;
import dev.arcana.bestiary.engine.Brain.Move;
import dev.arcana.bestiary.engine.Brain.Senses;
import dev.arcana.bestiary.engine.Brain.State;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Plain-Java checks for the enemy and health rules. No JUnit, no Minecraft.
 * Run from the repo root:
 *   javac -d /tmp/arcana-out bestiary/src/main/java/dev/arcana/bestiary/engine/*.java \
 *         bestiary/src/test/java/dev/arcana/bestiary/engine/BestiarySelfTest.java
 *   java -cp /tmp/arcana-out dev.arcana.bestiary.engine.BestiarySelfTest
 */
public final class BestiarySelfTest {
    private static int checks = 0;
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static boolean throwsBad(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    /** Damage of the staves' plain Spark Bolt, for how many hits an enemy should take. */
    private static final double SPARK = 3.0;

    private static Senses at(double distance) {
        return new Senses(true, distance, 0.0, true, false);
    }

    private static Senses hidden(double distance) {
        return new Senses(true, distance, 0.0, false, false);
    }

    private static Senses hurtAt(double distance, boolean clearLine) {
        return new Senses(true, distance, 0.0, clearLine, true);
    }

    /** A brain and everything it did, tick by tick. */
    private static final class Sim {
        final Brain brain;
        final List<Action> log = new ArrayList<>();

        Sim(EnemyStats stats, long seed) {
            brain = new Brain(stats, new SplittableRandom(seed));
        }

        Action tick(Senses s) {
            Action a = brain.tick(s);
            log.add(a);
            return a;
        }

        Sim run(Senses s, int ticks) {
            for (int i = 0; i < ticks; i++) {
                tick(s);
            }
            return this;
        }

        /** First tick at or after {@code from} where the brain is in {@code state}, or -1. */
        int first(State state, int from) {
            for (int i = from; i < log.size(); i++) {
                if (log.get(i).state() == state) {
                    return i;
                }
            }
            return -1;
        }

        List<Integer> windups(Attack.Kind kind) {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < log.size(); i++) {
                if (log.get(i).windup() != null && log.get(i).windup().kind() == kind) {
                    out.add(i);
                }
            }
            return out;
        }

        List<Integer> strikes(Attack.Kind kind) {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < log.size(); i++) {
                if (log.get(i).strike() != null && log.get(i).strike().kind() == kind) {
                    out.add(i);
                }
            }
            return out;
        }
    }

    private static Sim sim(EnemyType type) {
        return new Sim(type.stats(), 1);
    }

    /** A copy of an enemy's stats that never or always flees. */
    private static EnemyStats flee(EnemyType type, double chance) {
        EnemyStats s = type.stats();
        return new EnemyStats(s.maxHealth(), s.speed(), s.resistances(), s.headMultiplier(), s.wetDamagePerSec(),
                s.sightRange(), s.sightSlopeDeg(), s.alertTicks(), chance, s.attacks());
    }

    private static Attack attack(EnemyType type, Attack.Kind kind) {
        return type.stats().attacks().stream().filter(a -> a.kind() == kind).findFirst().orElse(null);
    }

    public static void main(String[] args) {
        health();
        playerRules();
        statBlocks();
        sight();
        noticing();
        attackTiming();
        attackChoice();
        fleeing();
        losingTheTarget();
        repeatable();
        shots();
        herds();
        enemiesTakingHits();
        gold();

        System.out.println("bestiary self-test: " + checks + " checks, " + failures + " failures");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void health() {
        Resistances none = Resistances.BASE;
        Health h = Health.full(100);
        Health.Hit hit = h.hit(DamageType.MELEE, 30, none);
        check(near(hit.after().current(), 70) && near(hit.dealt(), 30) && !hit.killed(), "health: 100 - 30 = 70");
        check(near(h.current(), 100), "health: a hit leaves the old value alone");
        check(near(hit.after().fraction(), 0.7), "health: 70 of 100 is 0.7 of the bar");
        Health.Hit kill = hit.after().hit(DamageType.MELEE, 500, none);
        check(kill.after().dead() && kill.killed() && near(kill.dealt(), 70), "health: overkill takes only what was left");
        Health.Hit again = kill.after().hit(DamageType.MELEE, 10, none);
        check(!again.killed() && near(again.dealt(), 0), "health: the dead can't be killed twice");
        check(kill.after().heal(50).dead(), "health: healing does not revive");
        check(near(hit.after().heal(10).current(), 80), "health: heals 10");
        check(near(hit.after().heal(500).current(), 100), "health: healing stops at the maximum");
        check(near(h.hit(DamageType.MELEE, -5, none).after().current(), 100), "health: negative damage does not heal");
        check(near(hit.after().heal(-5).current(), 70), "health: negative healing does not hurt");
        check(near(h.hit(DamageType.MELEE, Double.NaN, none).after().current(), 100), "health: NaN damage is ignored");
        check(h.hit(DamageType.OTHER, Double.POSITIVE_INFINITY, none).killed(), "health: endless damage kills");
        check(near(h.hit(DamageType.FIRE, Double.POSITIVE_INFINITY, none.with(DamageType.FIRE, 0)).after().current(), 100),
                "health: immune means immune, whatever the amount");
        check(throwsBad(() -> new Health(1, 0)) && throwsBad(() -> new Health(1, Double.NaN)), "health: needs a real maximum");

        // Two pellets on the same tick both count: no immunity after a hit.
        Health two = h.hit(DamageType.PROJECTILE, 7, none).after().hit(DamageType.PROJECTILE, 7, none).after();
        check(near(two.current(), 86), "health: two pellets at once take 14, got " + (100 - two.current()));

        Resistances half = none.with(DamageType.FIRE, 0.5);
        check(near(half.factor(DamageType.FIRE), 0.5) && near(none.factor(DamageType.FIRE), 1), "resistances: with() copies");
        check(near(half.factor(DamageType.FALL), 0), "resistances: with() keeps the others");
        check(throwsBad(() -> none.with(DamageType.FIRE, -1)), "resistances: no negative factor (damage that heals)");
    }

    private static void playerRules() {
        Health p = Health.full(PlayerRules.MAX_HEALTH);
        check(near(p.max(), 100), "player: 100 health");
        check(near(PlayerRules.fromVanilla(20), 100), "player: 20 vanilla points = 100");
        check(near(PlayerRules.damageTaken(DamageType.OTHER, 1, true), 5), "player: a cactus prick takes 5");
        check(near(PlayerRules.damageTaken(DamageType.MELEE, 7, false), 7), "player: our own numbers count as they are");
        check(near(PlayerRules.damageTaken(DamageType.EXPLOSION, 10, true), 20), "player: a vanilla blast is scaled, then cut");
        check(near(PlayerRules.damageTaken(DamageType.EXPLOSION, 45, false), 18), "player: our own blast is only cut");
        check(near(PlayerRules.damageTaken(DamageType.FALL, 1000, true), 0), "player: no fall takes anything");
        check(PlayerRules.LOW_HEALTH > 30 && PlayerRules.LOW_HEALTH < 35, "player: the bar warns at about a third");
        check(near(p.hit(DamageType.FALL, 1000, PlayerRules.RESISTANCES).after().current(), 100), "player: no fall damage");
        double bomb = p.hit(DamageType.EXPLOSION, EnemyShot.BOMB.blastDamage(0, 1), PlayerRules.RESISTANCES).dealt();
        check(near(bomb, 18), "player: a bomb at its centre takes 18, got " + bomb);
        check(near(p.hit(DamageType.PROJECTILE, 7, PlayerRules.RESISTANCES).dealt(), 7), "player: pellets hurt in full");
    }

    private static void statBlocks() {
        check(EnemyType.values().length == 45, "stats: thirty-six enemies, two friends, four animals, the Deepwright's helper and two guardians");
        for (EnemyType t : EnemyType.values()) {
            EnemyStats s = t.stats();
            check(attack(t, Attack.Kind.MELEE) == null || s.attacks().get(0).kind() == Attack.Kind.MELEE, "stats: " + t + " prefers a blow when it can land one");
            check(s.speed() > 0 && s.speed() < 1, "stats: " + t + " is slower than a player");
            check(near(s.fullHealth().hit(DamageType.FALL, 99, s.resistances()).dealt(), 0), "stats: " + t + " no fall damage");
            check(s.fleeChance() >= 0 && s.fleeChance() <= 1 && !(t.rooted() && s.fleeChance() > 0), "stats: " + t + " can flee, if it can move");
            for (Attack a : s.attacks()) {
                check(a.damageMax() < PlayerRules.MAX_HEALTH / 4, "stats: " + t + " needs more than four blows to kill");
                check(a.maxRange() <= s.sightRange(), "stats: " + t + " can see as far as it can attack");
            }
        }
        // Spark Bolts to kill: the same count as Noita's plain bolt needs on its versions of them.
        int[] hits = {2, 1, 4, 3, 25, 3, 4, 2, 5, 2, 17, 12, 29, 9, 9, 13, 15, 9, 9, 42, 50, 25, 84, 84, 110,
                34, 6, 75, 34, 47, 25, 167, 42, 17, 25, 223, 200, 750, 1167, 1, 13, 1, 3, 2, 1};
        for (EnemyType t : EnemyType.values()) {
            Health h = t.stats().fullHealth();
            int n = 0;
            while (!h.dead()) {
                h = h.hit(DamageType.PROJECTILE, SPARK, t.stats().resistances()).after();
                n++;
            }
            check(n == hits[t.ordinal()], "stats: " + t + " dies to " + hits[t.ordinal()] + " sparks, took " + n);
        }
        EnemyStats sapper = EnemyType.SAPPER.stats();
        EnemyStats gunner = EnemyType.SCATTERGUNNER.stats();
        EnemyStats adept = EnemyType.CINDER_ADEPT.stats();
        check(!sapper.fullHealth().hit(DamageType.EXPLOSION, EnemyShot.BOMB.blastDamage(0, 1), sapper.resistances()).killed(),
                "stats: a Sapper survives its own bomb");
        check(gunner.fullHealth().hit(DamageType.EXPLOSION, EnemyShot.BOMB.blastDamage(0, 1), gunner.resistances()).killed(),
                "stats: a Sapper's bomb kills a Scattergunner");
        check(near(adept.fullHealth().hit(DamageType.FIRE, 1000, adept.resistances()).dealt(), 0), "stats: Adept: fire does nothing");
        check(adept.wetDamagePerSec() > 0 && near(sapper.wetDamagePerSec(), 0), "stats: water hurts only the Adept");
        check(gunner.maxHealth() - SPARK * gunner.headMultiplier() < 1, "stats: a spark to the head all but kills a Scattergunner");
        check(EnemyType.SAPPER.stats().speed() < EnemyType.SHAMBLER.stats().speed()
                && EnemyType.SHAMBLER.stats().speed() < gunner.speed()
                && gunner.speed() < EnemyType.SKITTERLING.stats().speed(), "stats: Sapper slowest, Skitterling fastest");

        // The harder it hits, the longer the warning.
        int blow = attack(EnemyType.CINDER_ADEPT, Attack.Kind.MELEE).windupTicks();
        int fireball = attack(EnemyType.CINDER_ADEPT, Attack.Kind.SHOOT).windupTicks();
        int bomb = attack(EnemyType.SAPPER, Attack.Kind.SHOOT).windupTicks();
        int volley = attack(EnemyType.SCATTERGUNNER, Attack.Kind.SHOOT).windupTicks();
        check(blow < fireball && fireball < bomb && bomb < volley, "stats: wind-ups: blow < fireball < bomb < volley");

        SplittableRandom r = new SplittableRandom(5);
        Attack claws = attack(EnemyType.SHAMBLER, Attack.Kind.MELEE);
        Attack gun = attack(EnemyType.SCATTERGUNNER, Attack.Kind.SHOOT);
        boolean damageOk = true;
        int threes = 0;
        int fours = 0;
        for (int i = 0; i < 1000; i++) {
            double d = claws.rollDamage(r);
            damageOk &= d >= claws.damageMin() && d <= claws.damageMax();
            int n = gun.rollShots(r);
            threes += n == 3 ? 1 : 0;
            fours += n == 4 ? 1 : 0;
        }
        check(damageOk, "stats: rolled damage stays between the least and the most");
        check(threes + fours == 1000 && threes > 400 && fours > 400, "stats: volleys of 3 and 4, got " + threes + " and " + fours);
        check(throwsBad(() -> Attack.melee(2, 5, 5, 10, 1, 2)), "stats: an attack must outlast its wind-up");
        check(throwsBad(() -> Attack.melee(2, 5, 8, 7, 1, 2)), "stats: a cooldown can't be shorter than the attack");
        check(throwsBad(() -> Attack.shoot(null, 1, 1, 0, 5, 1, 2, 3)), "stats: a shooter needs a shot");
    }

    private static void sight() {
        EnemyStats shambler = EnemyType.SHAMBLER.stats();
        EnemyStats gunner = EnemyType.SCATTERGUNNER.stats();
        check(shambler.canSee(26, 0, true) && !shambler.canSee(26.1, 0, true), "sight: ends at its range");
        check(!shambler.canSee(3, 0, false), "sight: not through walls");
        check(shambler.canSee(10, 90, true) && shambler.canSee(10, -90, true), "sight: a Shambler sees straight up and down");
        check(gunner.canSee(10, 60, true) && !gunner.canSee(10, 61, true) && !gunner.canSee(10, -61, true),
                "sight: a Scattergunner misses what is steeply above or below");
        // It looks around twice a second and no more, however long it runs.
        Sim s = sim(EnemyType.SHAMBLER);
        int looks = 0;
        for (int i = 0; i < 200; i++) {
            looks += s.brain.willLook() ? 1 : 0;
            s.tick(Senses.NOTHING);
        }
        check(looks == 20, "sight: 20 looks in 200 ticks, got " + looks);
    }

    private static void noticing() {
        for (EnemyType t : EnemyType.values()) {
            Sim s = sim(t).run(Senses.NOTHING, 50);
            check(s.log.stream().allMatch(a -> a.state() == State.IDLE && a.move() == Move.WANDER && !a.noticed()),
                    "notice: " + t + " wanders while nobody is around");
            s.run(at(24), 100);
            int seen = -1;
            int count = 0;
            for (int i = 0; i < s.log.size(); i++) {
                if (s.log.get(i).noticed()) {
                    seen = seen < 0 ? i : seen;
                    count++;
                }
            }
            check(count == 1 && seen >= 50 && seen < 60, "notice: " + t + " notices once, within 10 ticks, at " + seen);
            // Whoever shoots that far does so at once, the others have to come closer.
            boolean far = t.stats().attacks().stream().anyMatch(a -> a.inRange(24));
            int chase = far ? s.first(State.ATTACK, 0) : s.first(State.CHASE, 0);
            check(chase - seen == t.stats().alertTicks(), "notice: " + t + " waits its " + t.stats().alertTicks()
                    + " alert ticks, waited " + (chase - seen));
            check(s.log.get(chase).move() == (far ? Move.STAY : Move.TOWARD), "notice: " + t + " then goes for the target");
        }
    }

    private static void attackTiming() {
        // Standing next to the target: blows land a wind-up after they start, one per cooldown, for every enemy.
        for (EnemyType t : EnemyType.values()) {
            Attack a = attack(t, Attack.Kind.MELEE);
            if (a == null) {
                continue;
            }
            Sim s = sim(t).run(at(1.0), 400);
            List<Integer> starts = s.windups(Attack.Kind.MELEE);
            List<Integer> lands = s.strikes(Attack.Kind.MELEE);
            check(lands.size() > 10, "timing: " + t + " keeps hitting, " + lands.size() + " blows");
            boolean windup = true;
            boolean reached = true;
            for (int i = 0; i < lands.size(); i++) {
                windup &= lands.get(i) - starts.get(i) == a.windupTicks();
                reached &= s.log.get(lands.get(i)).inReach();
            }
            check(windup && reached, "timing: " + t + " lands each blow " + a.windupTicks() + " ticks after starting it");
            // A Scattergunner also fires at arm's length between blows, so only the shortest gap is fixed.
            int shortest = Integer.MAX_VALUE;
            for (int i = 1; i < starts.size(); i++) {
                shortest = Math.min(shortest, starts.get(i) - starts.get(i - 1));
            }
            // A Rattler's gun is ready so often that a blow always has to wait for a burst.
            int wait = t == EnemyType.RATTLER ? 4 : 0;
            check(shortest == a.cooldownTicks() + wait, "timing: " + t + " swings every " + a.cooldownTicks() + " ticks, got " + shortest);
        }
        // Shots at a distance: one volley per cooldown.
        for (EnemyType t : List.of(EnemyType.SAPPER, EnemyType.SCATTERGUNNER, EnemyType.CINDER_ADEPT, EnemyType.BLIGHT_BLOAT,
                EnemyType.CAUSTIC_BLOAT, EnemyType.CINDERFLY, EnemyType.GLOAMWING, EnemyType.KILNWASP, EnemyType.SQUIB)) {
            Attack a = attack(t, Attack.Kind.SHOOT);
            List<Integer> starts = sim(t).run(at(12), Math.max(400, a.cooldownTicks() * 7)).windups(Attack.Kind.SHOOT);
            boolean even = starts.size() > 5;
            for (int i = 1; i < starts.size(); i++) {
                even &= starts.get(i) - starts.get(i - 1) == a.cooldownTicks();
            }
            check(even, "timing: " + t + " fires every " + a.cooldownTicks() + " ticks: " + starts);
        }
        // The attack keeps it busy for exactly its hold time, standing still.
        {
            Attack a = attack(EnemyType.SAPPER, Attack.Kind.SHOOT);
            Sim s = sim(EnemyType.SAPPER).run(at(12), 200);
            int start = s.windups(Attack.Kind.SHOOT).get(0);
            int free = s.first(State.CHASE, start);
            check(free - start == a.holdTicks(), "timing: a throw takes " + a.holdTicks() + " ticks, took " + (free - start));
            check(s.log.subList(start, free).stream().allMatch(x -> x.move() == Move.STAY), "timing: it stands still to throw");
        }
        // Stepping back during the wind-up dodges a blow, but not a shot.
        {
            Sim s = sim(EnemyType.SHAMBLER);
            while (s.tick(at(1.0)).windup() == null) {
                // wait for the swing
            }
            s.run(at(4.0), 4);
            Action land = s.log.get(s.log.size() - 1);
            check(land.strike() != null && !land.inReach(), "timing: a blow misses a target that stepped back");
            Sim g = sim(EnemyType.SCATTERGUNNER);
            while (g.tick(at(10)).windup() == null) {
                // wait for the volley
            }
            g.run(hidden(10), 12);
            check(g.log.get(g.log.size() - 1).strike() != null, "timing: a volley goes off even if you duck behind a wall");
        }
    }

    private static void attackChoice() {
        // Lunges start only beyond arm's length and within a few blocks.
        Sim near = sim(EnemyType.SHAMBLER).run(at(1.0), 200);
        Sim mid = sim(EnemyType.SHAMBLER).run(at(4.0), 200);
        Sim far = sim(EnemyType.SHAMBLER).run(at(9.0), 200);
        check(near.windups(Attack.Kind.LUNGE).isEmpty() && !near.windups(Attack.Kind.MELEE).isEmpty(), "choice: close up, claws only");
        List<Integer> lunges = mid.windups(Attack.Kind.LUNGE);
        check(mid.windups(Attack.Kind.MELEE).isEmpty() && lunges.size() > 2 && lunges.get(1) - lunges.get(0) == 40,
                "choice: at 4 blocks it lunges every 2 s: " + lunges);
        check(far.log.stream().allMatch(a -> a.windup() == null), "choice: at 9 blocks a Shambler can only walk");
        check(far.log.get(199).move() == Move.TOWARD, "choice: and it does walk");

        // No minimum range for the gun; the bomb is not thrown at arm's length.
        check(!sim(EnemyType.SCATTERGUNNER).run(at(2.0), 200).windups(Attack.Kind.SHOOT).isEmpty(),
                "choice: a Scattergunner fires at 2 blocks");
        check(sim(EnemyType.SAPPER).run(at(1.0), 200).windups(Attack.Kind.SHOOT).isEmpty(),
                "choice: a Sapper does not throw at its own feet");
        // Shooters keep coming between volleys: nothing in Noita's files makes them keep their distance.
        Sim gun = sim(EnemyType.SCATTERGUNNER).run(at(10), 300);
        check(gun.log.stream().anyMatch(a -> a.move() == Move.TOWARD) && gun.log.stream().noneMatch(a -> a.move() == Move.AWAY),
                "choice: a Scattergunner walks closer and never backs off unhurt");
        // Out of shooting range but in sight: it walks.
        Sim out = sim(EnemyType.SCATTERGUNNER).run(at(30), 100);
        check(out.log.stream().allMatch(a -> a.windup() == null) && out.log.get(99).move() == Move.TOWARD,
                "choice: a Scattergunner that sees you at 30 blocks comes closer first");
        // Never through a wall.
        check(sim(EnemyType.CINDER_ADEPT).run(hidden(8), 200).log.stream().allMatch(a -> a.windup() == null && a.state() == State.IDLE),
                "choice: nothing happens through a wall");
    }

    private static void fleeing() {
        // How often each one runs when hurt matches its chance.
        for (EnemyType t : EnemyType.values()) {
            int fled = 0;
            for (int seed = 0; seed < 4000; seed++) {
                Sim s = new Sim(t.stats(), seed);
                fled += s.tick(hurtAt(12, true)).state() == State.FLEE ? 1 : 0;
            }
            check(Math.abs(fled / 4000.0 - t.stats().fleeChance()) < 0.03, "flee: " + t + " runs " + t.stats().fleeChance()
                    + " of the time, got " + fled / 4000.0);
        }
        // Running: away, no attacks, for 2 to 4 seconds, then back to the chase.
        EnemyStats coward = flee(EnemyType.CINDER_ADEPT, 1.0);
        boolean timeOk = true;
        boolean awayOk = true;
        for (int seed = 0; seed < 200; seed++) {
            Sim s = new Sim(coward, seed);
            s.tick(hurtAt(12, true));
            int ticks = 1;
            while (s.tick(at(12)).state() == State.FLEE) {
                ticks++;
            }
            timeOk &= ticks >= Brain.FLEE_MIN_TICKS - 1 && ticks <= Brain.FLEE_MAX_TICKS;
            awayOk &= s.log.subList(0, ticks).stream().allMatch(a -> a.move() == Move.AWAY && a.windup() == null && a.strike() == null);
            awayOk &= s.log.get(ticks).state() == State.ATTACK || s.log.get(ticks).state() == State.CHASE;
        }
        check(timeOk, "flee: lasts 40 to 80 ticks");
        check(awayOk, "flee: runs away without attacking, then comes back");
        // Being hurt in the middle of a wind-up: a fleeing enemy loses the attack, a brave one finishes it.
        for (boolean runs : new boolean[]{true, false}) {
            Sim s = new Sim(flee(EnemyType.SCATTERGUNNER, runs ? 1.0 : 0.0), 3);
            while (s.tick(at(10)).windup() == null) {
                // wait for the volley
            }
            s.tick(hurtAt(10, true));
            s.run(at(10), 11);
            boolean fired = !s.strikes(Attack.Kind.SHOOT).isEmpty();
            check(fired != runs, "flee: hurt while aiming, " + (runs ? "it runs and doesn't fire" : "it fires anyway"));
        }
        // Shot from out of sight: it comes for you.
        Sim s = new Sim(flee(EnemyType.SHAMBLER, 0.0), 1);
        Action a = s.tick(hurtAt(15, false));
        check(a.state() == State.CHASE && a.noticed() && a.move() == Move.LAST_SEEN, "flee: hurt from hiding, it fights back");
    }

    private static void losingTheTarget() {
        Sim s = sim(EnemyType.SHAMBLER).run(at(12), 40);
        int from = s.log.size();
        s.run(hidden(12), 200);
        int lost = -1;
        for (int i = from; i < s.log.size() && lost < 0; i++) {
            lost = s.log.get(i).move() == Move.LAST_SEEN ? i : -1;
        }
        int idle = s.first(State.IDLE, from);
        check(lost >= from && lost < from + Brain.LOOK_EVERY, "lost: it misses you within half a second");
        check(idle - lost == Brain.MEMORY_TICKS - 1 || idle - lost == Brain.MEMORY_TICKS, "lost: gives up after 5 s, took "
                + (idle - lost) + " ticks");
        // Hiding stops a shooter: it remembers you, but starts nothing once it has seen that you are gone.
        Sim adept = sim(EnemyType.CINDER_ADEPT).run(at(12), 60).run(hidden(12), 90);
        List<Integer> fireballs = adept.windups(Attack.Kind.SHOOT);
        check(!fireballs.isEmpty() && fireballs.get(fireballs.size() - 1) < 60 + Brain.LOOK_EVERY
                && adept.log.get(149).move() == Move.LAST_SEEN, "lost: no new fireballs through a wall: " + fireballs);
        Sim gone = sim(EnemyType.SHAMBLER).run(at(12), 40).run(Senses.NOTHING, 1);
        check(gone.log.get(40).state() == State.IDLE, "lost: a dead target is dropped at once");
        s.run(at(12), 20);
        check(s.log.get(s.log.size() - 1).state() == State.CHASE, "lost: it can notice you again");
    }

    /** Random situations for every enemy: the same seed gives the same run, and no rule is ever broken. */
    private static void repeatable() {
        boolean same = true;
        boolean sane = true;
        for (EnemyType t : EnemyType.values()) {
            for (int seed = 0; seed < 50; seed++) {
                SplittableRandom world = new SplittableRandom(seed);
                Brain a = new Brain(t.stats(), new SplittableRandom(seed));
                Brain b = new Brain(t.stats(), new SplittableRandom(seed));
                int starts = 0;
                int strikes = 0;
                for (int i = 0; i < 1000; i++) {
                    Senses s = new Senses(world.nextInt(50) != 0, world.nextDouble(30), world.nextDouble(-90, 90),
                            world.nextInt(4) != 0, world.nextInt(40) == 0);
                    Action x = a.tick(s);
                    same &= x.equals(b.tick(s));
                    starts += x.windup() != null ? 1 : 0;
                    strikes += x.strike() != null ? 1 : 0;
                    sane &= (x.windup() == null && x.strike() == null) || x.state() == State.ATTACK;
                    sane &= x.strike() != null || !x.inReach();
                    sane &= strikes <= starts;
                }
                sane &= starts > 0 == !t.stats().attacks().isEmpty();
            }
        }
        check(same, "repeatable: the same seed gives the same run");
        check(sane, "repeatable: attacks only in ATTACK, and never a strike without a wind-up");
    }

    /** Flies a shot over level ground with nothing in the way, as the game does: move, then gravity. */
    private static double[] fly(EnemyShot.Velocity v, double gravity, int ticks) {
        double[] p = new double[3];
        double vy = v.y();
        for (int i = 0; i < ticks; i++) {
            p[0] += v.x();
            p[1] += vy;
            p[2] += v.z();
            vy -= gravity;
        }
        return p;
    }

    private static void shots() {
        SplittableRandom r = new SplittableRandom(9);
        for (EnemyShot s : EnemyShot.values()) {
            EnemyShot.Flight f = s.flight();
            // Aimed at a spot that a whole number of ticks away, it is exactly there after that many ticks.
            boolean lands = true;
            for (int ticks = 2; ticks <= f.lifeTicks(); ticks++) {
                double d = f.speed() * ticks;
                double up = Math.toRadians(r.nextDouble(-60, 60));
                double turn = r.nextDouble(0, 6);
                double x = d * Math.cos(up) * Math.cos(turn);
                double y = d * Math.sin(up);
                double z = d * Math.cos(up) * Math.sin(turn);
                double[] p = fly(s.launch(x, y, z), f.gravity(), ticks);
                lands &= Math.abs(p[0] - x) + Math.abs(p[1] - y) + Math.abs(p[2] - z) < 1e-6;
            }
            check(lands, "shots: " + s + " comes down where it was aimed");
            check(f.gravity() == 0.0 || s.launch(10, 0, 0).y() > 0.0, "shots: " + s + " is lobbed if it is heavy");
            check(s.launch(0, 0, 0).length() < 0.1, "shots: " + s + " at its own feet is no trouble");

            // Spread: always inside its cone, never faster or slower, and it does use the cone.
            EnemyShot.Velocity straight = s.launch(8, 1, -3);
            double widest = 0;
            boolean sameSpeed = true;
            for (int i = 0; i < 2000; i++) {
                EnemyShot.Velocity v = s.launch(8, 1, -3, r);
                sameSpeed &= Math.abs(v.length() - straight.length()) < 1e-9;
                double dot = v.x() * straight.x() + v.y() * straight.y() + v.z() * straight.z();
                widest = Math.max(widest, Math.toDegrees(Math.acos(Math.min(1, dot / v.length() / straight.length()))));
            }
            check(sameSpeed && widest <= f.spreadDeg() / 2 + 1e-5 && widest >= f.spreadDeg() / 2 * 0.9,
                    "shots: " + s + " spreads by " + f.spreadDeg() / 2 + " degrees either way, got " + widest);
            check(EnemyShot.scatter(new EnemyShot.Velocity(0, 1, 0), 10, r).length() > 0.99, "shots: straight up spreads too");
        }
        for (EnemyType t : EnemyType.values()) {
            Attack a = attack(t, Attack.Kind.SHOOT);
            if (a != null) {
                check(a.shot().flight().range() >= a.maxRange(), "shots: " + t + "'s " + a.shot() + " gets as far as it is fired");
            }
        }

        check(EnemyShot.ICE_SHARD.chillTicks() > 0 && EnemyShot.SLUG.chillTicks() == 0, "shots: only ice chills");
        check(java.util.Arrays.stream(EnemyShot.values()).allMatch(s -> (s.heals() > 0) == (s == EnemyShot.HEAL)
                && (s.heals() == 0 || s.hit().damage() == 0 && s.blast() == null)), "shots: only a Mender's heals, and it hurts nobody");
        check(attack(EnemyType.TORCHFRAME, Attack.Kind.SHOOT).maxRange() < 5, "shots: a flamethrower reaches only a few blocks");
        check(EnemyShot.GRENADE.blastDamage(0, 1) == 0 && !EnemyShot.GRENADE.rolls(), "shots: a grenade hurts by hitting, and can be stopped");
        check(EnemyShot.GRENADE.bounces(new EnemyShot.Velocity(0, -1, 0), 1, 4)
                && !EnemyShot.GRENADE.bounces(new EnemyShot.Velocity(0, -1, 0), 1, 0), "shots: it skips four times and no more");
        check(!EnemyShot.STORM_ORB.blast().sparesSource(), "shots: a storm orb gets its caster too");

        // Splashes: a bit of damage beside what was hit, for the poison only, and something left by each.
        check(near(EnemyShot.SLUDGE.splashDamage(0), 6) && near(EnemyShot.SLUDGE.splashDamage(0.6), 3)
                && near(EnemyShot.SLUDGE.splashDamage(1.2), 0), "shots: a splash of poison fades with distance");
        check(near(EnemyShot.ACID.splashDamage(0), 0) && near(EnemyShot.PELLET.splashDamage(0), 0), "shots: others don't splash");
        for (EnemyShot s : List.of(EnemyShot.SLUDGE, EnemyShot.ACID, EnemyShot.EMBER)) {
            check(s.splash().cells() > 0 && s.blast() == null, "shots: " + s + " leaves something and does not explode");
            check(s.flight().speed() < EnemyShot.FIREBALL.flight().speed(), "shots: " + s + " can be dodged more easily than a fireball");
        }

        // Bounces.
        EnemyShot.Velocity slant = new EnemyShot.Velocity(1, -0.2, 0);
        EnemyShot.Velocity steep = new EnemyShot.Velocity(0.2, -1, 0);
        check(EnemyShot.PELLET.bounces(slant, 0.2, 1) && !EnemyShot.PELLET.bounces(steep, 1, 1), "shots: a pellet only glances off");
        check(!EnemyShot.PELLET.bounces(slant, 0.2, 0), "shots: and only once");
        check(EnemyShot.BOMB.bounces(steep, 1, -1) && EnemyShot.BOMB.bounces(new EnemyShot.Velocity(0, 0, 0), 0, -1),
                "shots: a bomb bounces off anything, and lies still");
        check(!EnemyShot.FIREBALL.bounces(slant, 0.2, EnemyShot.FIREBALL.flight().bounces()), "shots: a fireball never bounces");

        for (double d : new double[] {3, 5, 7, 10, 14, 17}) {
            double off = bombStops(d);
            check(off > -0.3 && off < 2.0, "shots: a bomb thrown at a spot " + d + " blocks away stops near it, not " + off + " past it");
        }

        // Blasts.
        for (EnemyShot s : List.of(EnemyShot.BOMB, EnemyShot.FIREBALL, EnemyShot.GLITTERBOMB, EnemyShot.ACID_BURST)) {
            double r0 = s.blast().radius();
            check(near(s.blastDamage(0, 1), s.blast().damage()) && near(s.blastDamage(r0, 1), 0) && near(s.blastDamage(r0 + 5, 1), 0),
                    "blast: " + s + " all of it at the centre, nothing at the edge");
            check(near(s.blastDamage(r0 / 2, 1), s.blast().damage() / 2), "blast: " + s + " half of it halfway");
            check(near(s.blastDamage(0, 0.5), s.blast().damage() / 2) && near(s.blastDamage(0, 0), 0), "blast: " + s + " walls protect");
        }
        check(near(EnemyShot.PELLET.blastDamage(0, 1), 0), "blast: pellets have none");
        check(near(EnemyShot.FLARE.blastDamage(0, 1), 0) && EnemyShot.FLARE.blast().leavesFire(), "blast: a flare's burst only burns");
        check(EnemyShot.GLITTERBOMB.blast().damage() < EnemyShot.BOMB.blast().damage()
                && EnemyShot.GLITTERBOMB.flight().lifeTicks() < EnemyShot.BOMB.flight().lifeTicks(), "blast: a glitterbomb is weaker but sooner off");
        for (EnemyShot s : EnemyShot.values()) {
            check(s.rolls() == (s == EnemyShot.BOMB || s == EnemyShot.GLITTERBOMB), "shots: only bombs lie around: " + s);
        }
        check(PlayerRules.damageTaken(DamageType.EXPLOSION, EnemyShot.ACID_BURST.blastDamage(0, 1), false) < PlayerRules.MAX_HEALTH / 2,
                "blast: a Brood Bloat's end takes less than half of a player");
        check(EnemyShot.FIREBALL.blast().sparesSource() && !EnemyShot.BOMB.blast().sparesSource(),
                "blast: a Cinder Adept is safe from its own fireball, a Sapper not from its own bomb");
        // A fireball that hits a player squarely, and a whole volley.
        double fireball = PlayerRules.damageTaken(DamageType.FIRE, EnemyShot.FIREBALL.hit().damage(), false)
                + PlayerRules.damageTaken(DamageType.EXPLOSION, EnemyShot.FIREBALL.blastDamage(0, 1), false);
        check(near(fireball, 22), "blast: a fireball in the face takes 22, got " + fireball);
        check(4 * EnemyShot.PELLET.hit().damage() < 30, "shots: a full volley takes less than a third of a player");
    }

    /** How far past the spot it was thrown at a bomb is when it goes off, on open ground. */
    private static double bombStops(double distance) {
        EnemyShot bomb = EnemyShot.BOMB;
        double x = 0;
        double y = 1.1;
        EnemyShot.Velocity v = bomb.launch(distance, 0.1 - y, 0);
        for (int i = 0; i < bomb.flight().lifeTicks(); i++) {
            if (y + v.y() < 0) {
                x += v.x() * y / -v.y();
                y = 0.02;
                v = bomb.bounced(v, 0, 1, 0);
            } else {
                x += v.x();
                y += v.y();
                v = new EnemyShot.Velocity(v.x(), v.y() - bomb.flight().gravity(), v.z());
            }
        }
        return x - distance;
    }

    private static void gold() {
        for (EnemyType t : EnemyType.values()) {
            check(GoldRules.worth(t.stats().maxHealth()) == switch (t) {
                case CINDER_ADEPT, GLOAMWING -> 30;
                case BROOD_BLOAT -> 20;
                case MIREFLY -> 30;
                case STORM_ADEPT, FROST_ADEPT, HEXER -> 50;
                case GRITWORM, BREWER -> 30;
                case DELVEWORM -> 200;
                case GORGEWORM -> 1400;
                case STOKER -> 20;
                case WRIGHTLING -> 80;
                case WARCALLER, TREADHULK, TORCHFRAME -> 40;
                case CRAGBACK -> 60;
                case THORNBELL, PYREBEARER -> 100;
                case GRAVEGNAW -> 130;
                case KEEPER -> 240;
                case WROTH_KEEPER -> 360;
                default -> 10;
            }, "gold: what a " + t + " is worth");
        }
        check(GoldRules.worth(49.9) == 10 && GoldRules.worth(50) == 20, "gold: one more nugget every 25 health");
        check(GoldRules.nuggets(30).equals(List.of(10, 10, 10)), "gold: 30 falls as three nuggets");
        check(GoldRules.nuggets(330).equals(List.of(10, 10, 10, 10, 10, 200, 50, 10, 10, 10)), "gold: five small ones first, then big ones first");
        for (int amount : new int[] {10, 60, 1234560, 999990}) {
            check(GoldRules.nuggets(amount).stream().mapToInt(i -> i).sum() == amount, "gold: nuggets add up to " + amount);
        }
        check(GoldRules.nuggets(1_000_000).size() < 60, "gold: even a fortune is only a few nuggets");
        check(GoldRules.nuggets(330, true).equals(List.of(200, 50, 50, 10, 10, 10)), "gold: blood money falls big ones first");
        check(GoldRules.bloodHeals(10) == 2.0 && GoldRules.bloodHeals(1_000_000) == 20.0, "gold: what blood money heals");
        check(GoldRules.add(Integer.MAX_VALUE - 5, 10) == Integer.MAX_VALUE, "gold: a purse never runs over");
        check(GoldRules.canPay(50, 50) && !GoldRules.canPay(49, 50), "gold: you need the whole price");
        boolean refused = false;
        try {
            GoldRules.canPay(50, -1);
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check(refused, "gold: no negative prices");
    }

    private static void enemiesTakingHits() {
        EnemyStats sapper = EnemyType.SAPPER.stats();
        check(Math.abs(sapper.damageTaken(DamageType.EXPLOSION, 45, false) - 9) < 1e-9, "a Sapper lives through its own bomb");
        check(sapper.damageTaken(DamageType.FALL, 1000, false) == 0, "no enemy is hurt by falling");
        check(sapper.damageTaken(DamageType.PROJECTILE, 4, true) == 4, "a Sapper's head is nothing special");
        EnemyStats gunner = EnemyType.SCATTERGUNNER.stats();
        check(gunner.damageTaken(DamageType.PROJECTILE, 4, true) == 10, "a Scattergunner's head takes two and a half times as much");
        check(gunner.damageTaken(DamageType.PROJECTILE, 4, false) == 4, "and the rest of it does not");
        EnemyStats adept = EnemyType.CINDER_ADEPT.stats();
        check(adept.damageTaken(DamageType.FIRE, 50, false) == 0, "fire does nothing to a Cinder Adept");
        check(adept.damageTaken(DamageType.OTHER, -3, false) == 0, "a negative hit heals nobody");
    }

    private static void herds() {
        check(EnemyType.SAPPER.herd() == EnemyType.SCATTERGUNNER.herd(), "herds: Sappers and Scattergunners stick together");
        for (Herd a : Herd.values()) {
            check(!a.attacks(a), "herds: " + a + " leaves its own alone");
        }
        check(!Herd.RAIDERS.attacks(Herd.DEAD, 1), "herds: one step of love makes peace");
        check(Herd.DEAD.attacks(Herd.RAIDERS, -1) && !Herd.VERMIN.attacks(Herd.DEAD, -1) && Herd.VERMIN.attacks(Herd.DEAD, -2)
                && !Herd.CASTERS.attacks(Herd.DEAD, -2) && Herd.CASTERS.attacks(Herd.DEAD, -3), "herds: hatred spreads step by step");
        check(!Herd.DEAD.attacks(Herd.DEAD, -9), "herds: never within one");
        check(Herd.RAIDERS.attacks(Herd.DEAD) && !Herd.DEAD.attacks(Herd.RAIDERS), "herds: raiders hunt the dead, not the other way round");
        check(Herd.RAIDERS.attacks(Herd.RODENTS) && Herd.RODENTS.attacks(Herd.BATS) && Herd.RODENTS.attacks(Herd.FLIES)
                && !Herd.BATS.attacks(Herd.RODENTS), "herds: raiders hunt rats, rats hunt what flutters");
        check(EnemyType.BLIGHT_BLOAT.herd() == EnemyType.CAUSTIC_BLOAT.herd(), "herds: bloats don't mind each other's spit");
        check(java.util.Arrays.stream(EnemyType.values()).filter(EnemyType::flies).count() == 18, "herds: eighteen of them fly");
        check(java.util.Arrays.stream(EnemyType.values()).noneMatch(t -> t.flies() && t.jets()), "herds: whoever has wings needs no jetpack");
        check(Herd.FROST.attacks(Herd.FLAMES) && Herd.FLAMES.attacks(Herd.FROST) && Herd.FROST.attacks(Herd.BLOATS)
                && !Herd.BLOATS.attacks(Herd.FROST) && !Herd.FROST.attacks(Herd.RAIDERS), "herds: ice and fire are at war");
        check(Herd.GIANTS.attacks(Herd.RAIDERS) && !Herd.RAIDERS.attacks(Herd.GIANTS) && !Herd.GIANTS.attacks(Herd.FROST)
                && !Herd.GIANTS.attacks(Herd.FLOWERS), "herds: giants spare ice and flowers");
        check(Herd.RODENTS.attacks(Herd.FLAMES) && Herd.FLAMES.attacks(Herd.RODENTS), "herds: rats and burning skulls hate each other");

        check(Herd.FRIENDS.attacks(Herd.DEAD, 9) && Herd.CASTERS.attacks(Herd.FRIENDS, 9),
                "herds: friends of the players are everyone's enemy, however much love there is");
        check(java.util.Arrays.stream(EnemyType.values()).filter(EnemyType::takesStaffs).noneMatch(EnemyType::flies)
                && !EnemyType.SHAMBLER.takesStaffs() && !EnemyType.SQUIB.takesStaffs(), "staffs: only those with a trade take them");

        check(java.util.Arrays.stream(Herd.values()).noneMatch(h -> Herd.HELPLESS.attacks(h, -9)) && Herd.CASTERS.attacks(Herd.HELPLESS)
                && Herd.DEAD.attacks(Herd.HELPLESS) && !Herd.RAIDERS.attacks(Herd.HELPLESS) && !Herd.FRIENDS.attacks(Herd.HELPLESS),
                "herds: a sheep hurts nobody, and most eat it");
        check(EnemyType.PADDLER.isShape() && EnemyType.SHAMBLER.isShape() && !EnemyType.KEEPER.isShape()
                && !EnemyType.WRIGHTLING.isShape() && !EnemyType.COBBLING.isShape(), "shapes: nearly anything");

        // Who a Mender looks after, and who would touch one.
        check(EnemyType.MENDER.mends(Herd.RAIDERS) && EnemyType.MENDER.mends(Herd.MENDERS) && !EnemyType.MENDER.mends(Herd.DEAD)
                && !EnemyType.LOBBER.mends(Herd.RAIDERS), "herds: Menders patch up raiders and each other");
        check(java.util.Arrays.stream(Herd.values()).noneMatch(h -> h != Herd.FRIENDS && h.attacks(Herd.MENDERS)) && !EnemyType.MENDER.takesStaffs(),
                "herds: no enemy hunts a healer (the players' friends do), and it carries no staff");
        check(Herd.MACHINES.attacks(Herd.FROST) && Herd.FROST.attacks(Herd.MACHINES) && !Herd.MACHINES.attacks(Herd.RAIDERS),
                "herds: machines and ice are at war");

        // A Warcaller's calls: one at the first scratch, then one per fifth, and never a crowd.
        check(Brood.calls(EnemyType.WARCALLER, 100, 100, 99, 0) == 1 && Brood.calls(EnemyType.WARCALLER, 100, 99, 81, 0) == 0
                && Brood.calls(EnemyType.WARCALLER, 100, 81, 79, 0) == 1, "calls: the first scratch, then every fifth");
        check(Brood.calls(EnemyType.WARCALLER, 100, 100, 0, 0) == Brood.CALLS, "calls: all five if one hit kills it");
        int called = 0;
        for (int h = 100; h > 0; h -= 3) {
            called += Brood.calls(EnemyType.WARCALLER, 100, h, Math.max(0, h - 3), 0);
        }
        check(called == Brood.CALLS, "calls: five in a life however it dies, got " + called);
        check(Brood.calls(EnemyType.WARCALLER, 100, 100, 0, Brood.MOST_LOBBERS - 1) == 1
                && Brood.calls(EnemyType.WARCALLER, 100, 100, 0, Brood.MOST_LOBBERS + 2) == 0, "calls: only so many Lobbers");
        check(Brood.calls(EnemyType.LOBBER, 25, 25, 0, 0) == 0, "calls: nobody else calls");

        check(Brood.calls(EnemyType.WARCALLER, 300, 300, 250, 0) == 1 && Brood.calls(EnemyType.WARCALLER, 300, 250, 239, 0) == 1,
                "calls: a fifth of what a deeper one has");

        // Worms.
        check(Herd.WORMS.attacks(Herd.RAIDERS) && Herd.RAIDERS.attacks(Herd.WORMS) && !Herd.WORMS.attacks(Herd.CASTERS)
                && Herd.CASTERS.attacks(Herd.WORMS) && !Herd.BLOATS.attacks(Herd.WORMS) && Herd.WORMS.attacks(Herd.BLOATS),
                "herds: a worm eats nearly everyone but mages");
        check(Burrow.feels(0) == 16 && Burrow.feels(-1) == 16 && Burrow.feels(1) == 32 && Burrow.feels(9) == 48,
                "worms feel who draws them from farther, up to three times as far");
        check(!Burrow.stoppedBy(0.5) && !Burrow.stoppedBy(6.0) && Burrow.stoppedBy(30) && Burrow.stoppedBy(-1),
                "worms: through all rock, but not into a rest room");
        for (EnemyType t : EnemyType.values()) {
            Burrow b = t.burrow();
            if (b == null) {
                continue;
            }
            EnemyShot.Velocity v = new EnemyShot.Velocity(0, 0, 0);
            double x = 0;
            double y = 0;
            double z = 0;
            double nearest = 99;
            boolean bends = true;
            for (int i = 0; i < 200; i++) {
                EnemyShot.Velocity to = b.next(v, 9 - x, 4 - y, -5 - z, true, true);
                if (v.length() > 1e-6) {
                    double cos = (v.x() * to.x() + v.y() * to.y() + v.z() * to.z()) / v.length() / to.length();
                    bends &= Math.toDegrees(Math.acos(Math.min(1, cos))) <= b.huntTurnDeg() + 1e-6;
                }
                v = to;
                x += v.x();
                y += v.y();
                z += v.z();
                nearest = Math.min(nearest, Math.sqrt((9 - x) * (9 - x) + (4 - y) * (4 - y) + (-5 - z) * (-5 - z)));
            }
            check(nearest < 0.3 && bends, "worms: " + t + " gets to its prey and never turns on the spot, " + nearest);
            check(near(v.length(), b.hunt()), "worms: " + t + " hunts at its speed, " + v.length());
            // Straight up out of the floor: a leap of a few blocks, and down again.
            v = new EnemyShot.Velocity(0, b.hunt(), 0);
            double high = 0;
            double h = 0;
            for (int i = 0; i < 100 && h >= 0; i++) {
                v = b.next(v, 0, 9, 0, false, true);
                h += v.y();
                high = Math.max(high, h);
            }
            check(h < 0 && high > 1 && high < 5, "worms: " + t + " leaps " + high + " blocks and falls back");
            EnemyShot.Velocity behind = b.next(new EnemyShot.Velocity(b.hunt(), 0, 0), -5, 0, 0, true, true);
            check(behind.x() > 0 && Math.abs(behind.z()) + Math.abs(behind.y()) > 0, "worms: it can turn round for what is right behind it");
        }
        check(EnemyType.GRITWORM.burrow().eats() == 0 && EnemyType.DELVEWORM.burrow().eats() > 1
                && EnemyType.GORGEWORM.burrow().eats() > EnemyType.DELVEWORM.burrow().eats(), "worms: the bigger, the wider the tunnel");

        boss();
        guardians();
        sharedPurse();
        toughness();
        hurtLook();

        // Health by layer.
        for (EnemyType t : EnemyType.values()) {
            check(Depth.health(t, 0) == t.stats().maxHealth() && Depth.health(t, -3) == Depth.health(t, 0),
                    "depth: " + t + " starts with its own health");
            check(Depth.health(t, Depth.LAYERS - 1) == Depth.health(t, 99), "depth: nothing changes below the last layer");
            for (int layer = 0; layer < Depth.LAYERS; layer++) {
                check(Depth.health(t, layer) >= t.stats().maxHealth(), "depth: " + t + " is never weaker than at the top");
            }
        }
        check(Depth.health(EnemyType.SCATTERGUNNER, 1) == 22 && Depth.health(EnemyType.SCATTERGUNNER, 6) == 22,
                "depth: feeble in the first layer only");
        check(Depth.health(EnemyType.LONGSHOT, 3) == 45 && Depth.health(EnemyType.LONGSHOT, 4) == 90
                && Depth.health(EnemyType.LONGSHOT, 5) == 155, "depth: a Longshot gets tougher twice");
        check(Depth.health(EnemyType.RATTLER, 4) == 50 && Depth.health(EnemyType.RATTLER, 5) == 25,
                "depth: the jungle's Rattlers are the toughest");
        check(Depth.health(EnemyType.GNAWER, 6) == Depth.health(EnemyType.GNAWER, 0), "depth: some have one health everywhere");

        // Broods.
        double full = EnemyType.BROOD_BLOAT.stats().maxHealth();
        check(!Brood.splits(EnemyType.BROOD_BLOAT, full, Brood.SPLIT_HEALTH + 1), "brood: still whole");
        check(Brood.splits(EnemyType.BROOD_BLOAT, Brood.SPLIT_HEALTH + 1, Brood.SPLIT_HEALTH), "brood: splits when nearly dead");
        check(!Brood.splits(EnemyType.BROOD_BLOAT, Brood.SPLIT_HEALTH, 0), "brood: but only once");
        check(Brood.splits(EnemyType.BROOD_BLOAT, full, 0), "brood: also when one hit kills it");
        check(!Brood.splits(EnemyType.CAUSTIC_BLOAT, 10, 0), "brood: other bloats don't");
        check(Brood.hatches(0) && !Brood.hatches(Brood.MOST_DUSKWINGS), "brood: only so many Duskwings");
    }

    private static void boss() {
        // What it stands.
        check(BossRules.health(0) > 1000 && BossRules.health(0) < 1500, "boss: health of the plain fight " + BossRules.health(0));
        for (int n = 0; n < 12; n++) {
            check(BossRules.health(n + 1) - BossRules.health(n) > (n == 0 ? 0 : BossRules.health(n) - BossRules.health(n - 1)),
                    "boss: every bit of strength adds more than the last, at " + n);
            for (DamageType d : DamageType.values()) {
                check(BossRules.resistances(n + 1).factor(d) <= BossRules.resistances(n).factor(d), "boss: never softer, " + d + " at " + n);
            }
        }
        check(BossRules.resistances(0).factor(DamageType.MELEE) == 2 && BossRules.resistances(0).factor(DamageType.PROJECTILE) == 0.3,
                "boss: kick it");
        check(BossRules.ragesAt(1200) == 225 && BossRules.ragesAt(5000) == 500 && BossRules.ragesAt(99999) == 1000, "boss: when it rages");
        check(BossRules.shieldBursts(0) && !BossRules.shieldBursts(1), "boss: the shield of a harder fight holds");

        // A long fight at a middling distance.
        for (int strength : new int[] {0, 2, 6}) {
            BossMind mind = new BossMind(strength);
            SplittableRandom dice = new SplittableRandom(strength + 3);
            java.util.Map<BossMind.Act, Integer> did = new java.util.EnumMap<>(BossMind.Act.class);
            double full = BossRules.health(strength);
            boolean shutWhileActing = false;
            boolean openRing = false;
            boolean fewRings = false;
            int idle = 0;
            int longestIdle = 0;
            int between = 0;
            int mostBetween = 0;
            for (int i = 0; i < 20_000; i++) {
                List<BossMind.Order> orders = mind.tick(new BossMind.Senses(12, full, full, 0), dice);
                idle = orders.isEmpty() ? idle + 1 : 0;
                longestIdle = Math.max(longestIdle, idle);
                for (BossMind.Order o : orders) {
                    did.merge(o.act(), 1, Integer::sum);
                    shutWhileActing |= !mind.eyeOpen() && o.act() != BossMind.Act.CLEANSE;
                    if (o.act() == BossMind.Act.RING || o.act() == BossMind.Act.FOUNTAIN) {
                        openRing |= !mind.shielded() || mind.move() != BossMind.Move.HOME;
                    }
                    fewRings |= o.act() == BossMind.Act.RING && o.count() < 5 + strength;
                    between = o.act() == BossMind.Act.CLEANSE ? 0 : between;
                }
                mostBetween = Math.max(mostBetween, ++between);
            }
            check(!shutWhileActing, "boss: it opens its shutters before it does anything, strength " + strength);
            check(!openRing, "boss: rings and fire come from its place and from behind the shield, strength " + strength);
            check(!fewRings, "boss: at least five orbs to a ring");
            check(did.containsKey(BossMind.Act.RING) && did.containsKey(BossMind.Act.FOUNTAIN) && did.containsKey(BossMind.Act.HELPER)
                    && did.containsKey(BossMind.Act.CLEANSE) && !did.containsKey(BossMind.Act.SLAM) && !did.containsKey(BossMind.Act.SPRAY)
                    && !did.containsKey(BossMind.Act.RAGE), "boss: what it does at a distance: " + did);
            check(did.containsKey(BossMind.Act.SEEKER) == strength >= 2, "boss: seekers only in a harder fight");
            check(did.get(BossMind.Act.RING) > 3 * did.get(BossMind.Act.HELPER), "boss: mostly rings: " + did);
            check(longestIdle < 400, "boss: never idle for long: " + longestIdle);
            check(mostBetween < 3000, "boss: it clears up now and then: " + mostBetween);
            check(!mind.digging() && !mind.raging(), "boss: still in its hall, and calm");
        }

        // Enough helpers.
        BossMind crowded = new BossMind(0);
        SplittableRandom dice = new SplittableRandom(8);
        boolean another = false;
        for (int i = 0; i < 5000; i++) {
            another |= crowded.tick(new BossMind.Senses(12, 1200, 1200, 3), dice).stream().anyMatch(o -> o.act() == BossMind.Act.HELPER);
        }
        check(!another, "boss: three helpers are enough");

        // Too close.
        BossMind near = new BossMind(0);
        int slam = -1;
        for (int i = 0; i < 100 && slam < 0; i++) {
            if (near.tick(new BossMind.Senses(3, 1200, 1200, 0), dice).stream().anyMatch(o -> o.act() == BossMind.Act.SLAM)) {
                slam = i;
            }
        }
        check(slam >= 15 && slam < 25 && near.move() == BossMind.Move.DODGE, "boss: a blow, once its shutters are open: " + slam);
        check(EnemyShot.SLAM.flight().lifeTicks() >= 25 && EnemyShot.SLAM.blastDamage(0, 1) > PlayerRules.MAX_HEALTH
                && EnemyShot.SLAM.blast().radius() <= BossRules.CLOSE, "boss: the blow kills, but you can get out of it");

        // Far, further, gone.
        BossMind far = new BossMind(0);
        far.tick(new BossMind.Senses(50, 1200, 1200, 0), dice);
        check(far.move() == BossMind.Move.CHASE && !far.digging(), "boss: it follows whoever runs");
        for (int i = 0; i < 120; i++) {
            far.tick(new BossMind.Senses(90, 1200, 1200, 0), dice);
        }
        check(far.digging(), "boss: through rock if it has to");
        boolean home = false;
        for (int i = 0; i < 3000; i++) {
            far.tick(new BossMind.Senses(12, 1200, 1200, 0), dice);
            home |= far.move() == BossMind.Move.HOME;
        }
        check(far.digging() && !home, "boss: and it doesn't go home again");

        // Its last tenth.
        BossMind rage = new BossMind(0);
        for (int i = 0; i < 300; i++) {
            rage.tick(new BossMind.Senses(12, 226, 1200, 0), dice);
        }
        check(!rage.raging(), "boss: not yet");
        check(rage.tick(new BossMind.Senses(12, 225, 1200, 0), dice).stream().anyMatch(o -> o.act() == BossMind.Act.RAGE)
                && rage.raging() && rage.eyeOpen() && !rage.shielded(), "boss: it loses its shutters at once");
        java.util.Set<BossMind.Act> last = java.util.EnumSet.noneOf(BossMind.Act.class);
        boolean closed = false;
        for (int i = 0; i < 3000; i++) {
            rage.tick(new BossMind.Senses(12, 100, 1200, 0), dice).forEach(o -> last.add(o.act()));
            closed |= !rage.eyeOpen() || rage.shielded();
        }
        check(last.equals(java.util.EnumSet.of(BossMind.Act.SPRAY, BossMind.Act.SLAM, BossMind.Act.CLEANSE)) && !closed,
                "boss: then only sprays and blows, with no shield: " + last);
        BossMind saved = new BossMind(0, true, true);
        check(saved.raging() && saved.digging() && saved.eyeOpen()
                && saved.tick(new BossMind.Senses(12, 100, 1200, 0), dice).isEmpty(), "boss: a saved one goes on, without raging anew");

        BossMind told = new BossMind(0);
        told.insist(BossMind.Phase.RINGS);
        told.tick(new BossMind.Senses(12, 1200, 1200, 0), dice); // its shutters are about to open, and then:
        told.insist(BossMind.Phase.FOUNTAIN);
        List<BossMind.Order> first = List.of();
        for (int i = 0; i < 60 && first.isEmpty(); i++) {
            first = told.tick(new BossMind.Senses(12, 1200, 1200, 0), dice);
        }
        check(!first.isEmpty() && first.getFirst().act() == BossMind.Act.FOUNTAIN && told.eyeOpen(), "boss: it does what it is told, for a test");
        double edge = BossRules.SHIELD;
        check(BossRules.entersShield(edge + 1, 0, 0, -2, 0, 0) && BossRules.entersShield(edge + 1, 0, 0, -50, 0, 0),
                "shield: stops what comes in, however fast");
        check(!BossRules.entersShield(edge + 1, 0, 0, 2, 0, 0) && !BossRules.entersShield(edge + 3, 0, 0, -1, 0, 0)
                && !BossRules.entersShield(edge + 1, edge + 1, 0, -9, 0, 0), "shield: not what flies past, away or is not there yet");
        check(!BossRules.entersShield(1, 0, 0, -1, 0, 0), "shield: whoever is inside can shoot");
        check(EnemyShot.ORB.ghostly() && !EnemyShot.PELLET.ghostly() && !EnemyShot.SLAM.touches() && EnemyShot.ORB.touches(),
                "boss: orbs pass walls");
        check(EnemyType.WRIGHTLING.summoned() && java.util.Arrays.stream(EnemyType.values()).filter(EnemyType::summoned).count() == 7,
                "boss: only its helper and what spells call come from nowhere");
    }

    private static void hurtLook() {
        check(HurtLook.hit(0, 0) == 0 && HurtLook.hit(0, -5) == 0, "hurt: healing shows nothing");
        check(HurtLook.hit(0, 1) == HurtLook.LEAST && HurtLook.hit(0, 500) == 1, "hurt: from faint to full");
        check(HurtLook.hit(0.8, 2) == 0.8 && HurtLook.hit(0.2, 25) > 0.8, "hurt: the stronger one shows");
        check(HurtLook.fade(1, HurtLook.FADE_SECONDS) == 0 && HurtLook.fade(1, 0.1) > 0.5 && HurtLook.fade(0.1, 9) == 0, "hurt: gone in a moment");
        check(HurtLook.low(PlayerRules.LOW_HEALTH + 0.1) == 0 && HurtLook.low(PlayerRules.LOW_HEALTH) == HurtLook.LOW_FROM, "hurt: glows where the bar warns");
        check(HurtLook.low(10) > HurtLook.low(30) && HurtLook.low(0) == 1 && HurtLook.low(-3) == 1, "hurt: more with less left");
        HurtLook.Eye eye = new HurtLook.Eye(100, null);
        check(eye.see(100, null, 0.02) == 0 && eye.see(60, null, 0.02) == 1, "hurt: a hit shows");
        check(eye.see(60, null, 1) == 0, "hurt: and is over");
        check(eye.see(8, "sheep", 0.02) == 0, "hurt: becoming a sheep is no hit");
        check(eye.see(3, "sheep", 0.02) > 0, "hurt: a hit on the sheep is, even right after");
        eye.see(3, "sheep", 1);
        check(eye.see(60, null, 0.02) == 0 && eye.see(40, null, 0.02) > 0.5, "hurt: back again, and hit");
        eye = new HurtLook.Eye(100, null);
        check(eye.see(100, "sheep", 0.02) == 0 && eye.see(8, "sheep", 0.1) == 0, "hurt: the sheep's health may come a little later");
        eye.see(8, null, 0.02);
        check(eye.see(5, null, 0.05) == 0, "hurt: and so may their own, even if it is less");
        for (int i = 0; i < 10; i++) {
            eye.see(5, null, 0.1);
        }
        check(eye.see(2, null, 0.02) > 0, "hurt: but not for long");
    }

    private static void toughness() {
        check(Toughness.times(Toughness.NORMAL) == 1.0 && Toughness.times(Toughness.MOST) == 3.0, "toughness: from 1 to 3");
        check(Toughness.times(0) == 1.0 && Toughness.times(99) == 3.0, "toughness: never beyond");
        for (int q = Toughness.NORMAL; q <= Toughness.MOST; q++) {
            check(Toughness.quarters(q / 4.0) == q, "toughness: every quarter is a step: " + q);
        }
        check(Toughness.quarters(1.3) < 0 && Toughness.quarters(0.75) < 0 && Toughness.quarters(3.25) < 0
                && Toughness.quarters(Double.NaN) < 0, "toughness: and nothing else is");
        check(Toughness.label(4).equals("1x") && Toughness.label(7).equals("1.75x") && Toughness.label(10).equals("2.5x"), "toughness: labels");
        check(Toughness.divisor(100, 100, 3) == 3 && Toughness.divisor(50, 60, 1) == 1, "toughness: what a point is divided by");
        for (EnemyType t : EnemyType.values()) {
            check(Toughness.Whose.of(t) == (t.boss() ? Toughness.Whose.BOSSES : Toughness.Whose.ENEMIES), "toughness: whose setting for " + t);
        }
        for (EnemyType t : new EnemyType[] {EnemyType.WRIGHTLING, EnemyType.KEEPER, EnemyType.WROTH_KEEPER}) {
            check(Toughness.Whose.of(t) == Toughness.Whose.ENEMIES, "toughness: no boss: " + t);
        }
        for (EnemyType t : EnemyType.values()) {
            for (int layer = 0; layer < Depth.LAYERS; layer++) {
                double full = Depth.health(t, layer);
                double holds = Math.min(1024, full);
                check(near(holds * Toughness.divisor(full, holds, 3), full * 3), "toughness: " + t + " stands three times its health, "
                        + "though Minecraft holds 1024 at most");
            }
        }
    }

    private static void sharedPurse() {
        SharedPurse purse = new SharedPurse();
        purse.adopt(30);
        purse.adopt(45);
        check(purse.gold() == 75, "purse: the old ones are added together");
        purse.add(25);
        check(!purse.spend(101) && purse.gold() == 100, "purse: all or nothing");
        check(purse.spend(60) && !purse.spend(60) && purse.gold() == 40, "purse: two can't both spend the same gold");
        SharedPurse saved = new SharedPurse(purse.gold(), purse.settled());
        saved.adopt(5);
        check(saved.gold() == 45, "purse: someone from before may come back later");
        purse.empty();
        check(purse.gold() == 0 && purse.settled(), "purse: a new run starts with none");
        purse.add(10);
        purse.adopt(500);
        check(purse.gold() == 10, "purse: gold from before that run stays gone");
        purse.add(Integer.MAX_VALUE);
        check(purse.gold() == Integer.MAX_VALUE && purse.spend(Integer.MAX_VALUE) && purse.gold() == 0, "purse: it never runs over");
        check(new SharedPurse(-5, false).gold() == 0, "purse: never below nothing");
    }

    private static void guardians() {
        for (EnemyType t : EnemyType.values()) {
            check(t.guards() == !t.shells().isEmpty() && t.guards() == (t == EnemyType.KEEPER || t == EnemyType.WROTH_KEEPER),
                    "guardians: only they have shields, not " + t);
            check(!t.guards() || !t.summoned() && !t.takesStaffs() && t.flies(), "guardians: they pay, fly and leave staffs alone");
        }
        check(EnemyType.WROTH_KEEPER.stats().maxHealth() > EnemyType.KEEPER.stats().maxHealth()
                && EnemyType.WROTH_KEEPER.shells().size() == 2, "guardians: the second is the tougher one");

        Shield shield = new Shield(EnemyType.KEEPER.shells().getFirst());
        check(!shield.isUp() && !shield.stops(1), "shield: not there at once");
        for (int i = 0; i < 60; i++) {
            shield.tick();
        }
        check(shield.stops(500) && !shield.stops(1), "shield: one heavy shot is stopped, and the next gets through");
        for (int i = 0; i < 11; i++) {
            shield.tick();
        }
        check(shield.isUp(), "shield: up again after half a second");
        Shield steady = new Shield(new Shield.Shell(3, 0.4));
        int through = 0;
        for (int i = 0; i < 400; i++) {
            steady.tick();
            through += i % 4 == 0 && !steady.stops(8) ? 1 : 0;
        }
        check(through > 40 && through < 90, "shield: of a quick staff's shots most get through, but not all: " + through + " of 100");
        check(Shield.enters(3, 5, 0, 0, -30, 0, 0) && !Shield.enters(3, 2, 0, 0, -30, 0, 0), "shield: only from outside");

        check(Chase.starts(16, true) && !Chase.starts(16, false) && Chase.starts(5, false) && !Chase.starts(30, true), "chase: when it starts");
        check(Chase.speed(3) == 0 && Chase.speed(100) == 0, "chase: not close by, and not at the end of the world");
        check(Chase.speed(10) < Chase.speed(25) && Chase.speed(60) < 0.35 && Chase.speed(5) > 0.15, "chase: faster the further they are");
        check(Chase.eats(50) && Chase.eats(0) && !Chase.eats(-1), "chase: it eats all but bedrock");
        check(EnemyShot.GRUDGE.turnDeg() > 0 && EnemyShot.WRATH.turnDeg() > 0 && EnemyShot.WRATH.blast().sparesSource(), "guardians: big orbs find you");
        check(EnemyShot.BEAD.flight().range() > 4.5 && EnemyShot.WROTH_BEAD.flight().range() >= 8, "guardians: beads reach as far as they are used");
    }
}
