package dev.arcana.perks.engine;

import java.util.Map;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.TriggerKind;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Path;
import dev.arcana.staves.engine.Shot;
import dev.arcana.staves.engine.ShotResult;
import dev.arcana.staves.engine.ShotRules;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.engine.WandState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** Checks of the perk rules, without Minecraft: {@code ./gradlew :perks:perkSelfTest}. */
public final class PerkSelfTest {

    private static final int SEEDS = 500;
    private static final UUID ANN = new UUID(0, 1);
    private static final UUID BEN = new UUID(0, 2);
    private static int checks;
    private static int failures;

    private PerkSelfTest() {
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + what);
        }
    }

    private static PerkRun run(long seed, UUID... players) {
        PerkRun run = new PerkRun(seed);
        for (UUID p : players) {
            run.join(p);
        }
        return run;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    public static void main(String[] args) {
        offerList();
        altars();
        coop();
        separate();
        rerolls();
        bargain();
        saving();
        shots();
        body();
        gold();
        foes();
        bombs();
        wards();
        matter();
        staves();
        flight();
        allies();
        System.out.println("perk self-test: " + checks + " checks, " + failures + " failures");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void offerList() {
        boolean allThere = true;
        boolean copiesFit = true;
        boolean several = false;
        for (long seed = 0; seed < SEEDS; seed++) {
            List<Perk> list = new PerkRun(seed).offers();
            allThere &= new HashSet<>(list).size() == Perks.all().size() - 1 && !list.contains(Perks.LONG_LEGS);
            for (Perk p : Perks.all()) {
                int n = Collections.frequency(list, p);
                copiesFit &= n <= (p.stacks() ? p.listCopies() : 1);
                several |= n > 1;
            }
        }
        check(allThere, "a1: every perk is in every list, but for Long Legs");
        check(copiesFit, "a1: no more copies than allowed");
        check(several, "a1: stacking perks are sometimes in it more than once");
        check(thinned("a b c d a").equals("a b c d"), "a1: a copy four places behind goes");
        check(thinned("a b c d e a").equals("a b c d e a"), "a1: five places behind, it stays");
        check(thinned("a a b a").equals("a b"), "a1: of several close together the first stays");
        check(new PerkRun(7).offers().equals(new PerkRun(7).offers()), "a2: same seed, same list");
        check(!new PerkRun(7).offers().equals(new PerkRun(8).offers()), "a2: another seed, another list");
    }

    private static String thinned(String letters) {
        List<String> list = new ArrayList<>(List.of(letters.split(" ")));
        OfferList.thin(list);
        return String.join(" ", list);
    }

    private static void altars() {
        PerkRun run = run(1, ANN);
        List<Perk> first = run.altarOffer();
        List<Perk> second = run.altarOffer();
        check(first.equals(run.offers().subList(0, 3)) && second.equals(run.offers().subList(3, 6)),
                "b1: altars show three perks each, in list order");

        run.take("Ann", Perks.WIDER_CHOICE);
        check(run.offerSize() == 4 && run.altarOffer().size() == 4, "b2: Wider Choice adds one");
        for (int i = 0; i < 10; i++) {
            run.take("Ann", Perks.WIDER_CHOICE);
        }
        check(run.count(Perks.WIDER_CHOICE) == 5 && run.offerSize() == 8, "b2: five times at most");

        check(run.vanishChance() == 1.0, "b3: the others always vanish");
        run.take("Ann", Perks.LUCKY_ALTARS);
        check(run.vanishChance() == 0.5, "b3: half the time with one Lucky Altars");
        run.take("Ann", Perks.LUCKY_ALTARS);
        check(run.vanishChance() == 0.25, "b3: a quarter with two");

        check(run.take("Ann", Perks.RICOCHET).equals(List.of(Perks.RICOCHET)) && run.take("Ann", Perks.RICOCHET).isEmpty(),
                "b4: a perk that doesn't stack can be taken once");
        boolean shown = false;
        for (int i = 0; i < 40; i++) {
            shown |= run.altarOffer().contains(Perks.RICOCHET);
        }
        check(!shown, "b4: and isn't offered again");

        // The list starts over, so altars never run dry.
        PerkRun wrap = run(3, ANN);
        List<Perk> seen = new ArrayList<>();
        while (seen.size() < wrap.offers().size() + 3) {
            seen.addAll(wrap.altarOffer());
        }
        check(seen.get(wrap.offers().size()).equals(wrap.offers().getFirst()), "b5: after the last perk comes the first");

        // Giving perks back.
        check(run.remove(Perks.WIDER_CHOICE) == 5 && run.offerSize() == 3, "b6: without Wider Choice, three again");
        run.clear();
        check(run.perksOf(ANN).isEmpty() && run.vanishChance() == 1.0 && run.isMember(ANN), "b6: clear takes all of them");
    }

    private static void coop() {
        PerkRun run = run(5, ANN, BEN);
        run.take("Ann", Perks.UNSHAKEN);
        check(run.perksOf(ANN).equals(run.perksOf(BEN)) && run.perksOf(BEN).equals(List.of(Perks.UNSHAKEN.id())),
                "c1: what one takes, everyone has");
        check(!run.canTake(Perks.UNSHAKEN) && !offered(run, Perks.UNSHAKEN), "c1: so nobody is offered it again");
        check(run.picks().equals(List.of(new PerkRun.Pick(Perks.UNSHAKEN.id(), "Ann"))), "c1: and it is known who took it");
        run.take("Ann", Perks.WIDER_CHOICE);
        run.take("Ben", Perks.WIDER_CHOICE);
        check(run.offerSize() == 5 && run.count(Perks.WIDER_CHOICE) == 2, "c2: copies add up, whoever takes them");
        check(!run.join(ANN) && run.perksOf(ANN).size() == 3, "c3: joining again changes nothing");

        // One-off changes: once for everyone, however late they come.
        run.take("Ann", Perks.STOUT_HEART);
        run.take("Ben", Perks.BRITTLE_FURY);
        run.take("Ann", Perks.STOUT_HEART);
        List<Perk> all = List.of(Perks.STOUT_HEART, Perks.BRITTLE_FURY, Perks.STOUT_HEART);
        check(run.owed(ANN).equals(all) && run.owed(BEN).equals(all), "c4: a change is owed to everyone, in order");
        check(!run.before(ANN, Perks.STOUT_HEART).contains(Perks.BRITTLE_FURY.id()), "c4: the first came before Brittle Fury");
        run.settle(ANN, Perks.STOUT_HEART);
        check(run.owed(ANN).equals(List.of(Perks.BRITTLE_FURY, Perks.STOUT_HEART)) && run.owed(BEN).equals(all),
                "c4: and settled for each on their own");
        check(run.before(ANN, Perks.STOUT_HEART).contains(Perks.BRITTLE_FURY.id()), "c4: the second came after it");
        UUID late = new UUID(0, 3);
        check(run.join(late) && run.perksOf(late).size() == 6 && run.owed(late).equals(all), "c5: who joins late gets everything");
        run.gainHealth(ANN, 0.5);
        run.remove(Perks.STOUT_HEART);
        check(run.owed(ANN).equals(List.of(Perks.BRITTLE_FURY)) && run.healthGained(ANN) == 0.0, "c6: taken away from everyone");
        run.clear();
        check(run.perksOf(late).isEmpty() && run.owed(BEN).isEmpty() && run.isMember(late), "c6: clear too");
        run.take("Ben", Perks.STOUT_HEART);
        check(run.owed(ANN).size() == 1, "c6: and it can be had again");
    }

    /** Worlds from before 2026-12-30, when everyone had perks of their own. */
    private static void separate() {
        String keen = Perks.KEEN_STRIKES.id();
        String heart = Perks.STOUT_HEART.id();
        String wind = Perks.SECOND_WIND.id();
        PerkRun run = PerkRun.fromSeparate(4, 9, 2, 1, new java.util.LinkedHashMap<>(Map.of(
                ANN, List.of(keen, heart, keen, PerkRun.SPENT_WIND, wind), BEN, List.of(Perks.UNSHAKEN.id(), keen, heart, heart))),
                Map.of(ANN, 0.5, BEN, 1.25));
        check(run.count(Perks.KEEN_STRIKES) == 2 && run.count(Perks.STOUT_HEART) == 2 && run.count(Perks.SECOND_WIND) == 2
                && run.count(Perks.UNSHAKEN) == 1 && run.picks().size() == 7, "f3: the most copies anyone had, not the sum");
        check(run.owed(ANN).equals(List.of(Perks.STOUT_HEART)) && run.owed(BEN).isEmpty(), "f3: only what someone lacks is owed");
        check(run.healthGained(ANN) == 0.5 && run.healthGained(BEN) == 1.25, "f3: health gained stays");
        check(run.perksOf(ANN).contains(PerkRun.SPENT_WIND) && !run.perksOf(BEN).contains(PerkRun.SPENT_WIND)
                && run.useSecondWind(ANN) && !run.useSecondWind(ANN), "f3: a used Second Wind stays used");
        check(run.altarNext() == 9 && run.rerollNext() == 2 && run.rerollPrice() == 200, "f3: and the altars go on");
    }

    private static boolean offered(PerkRun run, Perk perk) {
        for (int i = 0; i < 40; i++) {
            if (run.altarOffer().contains(perk)) {
                return true;
            }
        }
        return false;
    }

    private static void rerolls() {
        PerkRun run = run(9, ANN);
        check(run.rerollPrice() == 100, "d1: first price");
        List<Perk> list = run.offers();
        List<Perk> got = run.reroll(3);
        check(got.equals(List.of(list.getLast(), list.get(list.size() - 2), list.get(list.size() - 3))),
                "d1: rerolls come from the back of the list");
        check(run.rerollPrice() == 200 && run.altarOffer().equals(list.subList(0, 3)),
                "d1: the price doubles, altars are not affected");
        run.reroll(2);
        check(run.rerollPrice() == 400, "d1: and doubles again, however many perks were left");
        for (int i = 0; i < 100; i++) {
            run.reroll(1);
        }
        check(run.rerollPrice() > 0, "d2: the price never overflows");
    }

    private static void bargain() {
        PerkRun run = run(11, ANN);
        List<Perk> expected = run.offers().stream().filter(p -> p != Perks.BLIND_BARGAIN).limit(2).toList();
        List<Perk> got = run.take("Ann", Perks.BLIND_BARGAIN);
        check(got.equals(Stream.concat(Stream.of(Perks.BLIND_BARGAIN), expected.stream()).toList()),
                "e1: Blind Bargain gives the next two perks of the list");
        check(run.perksOf(ANN).equals(got.stream().map(Perk::id).toList()), "e1: all three are kept");
        boolean never = true;
        boolean fits = true;
        for (long seed = 0; seed < SEEDS; seed++) {
            PerkRun r = run(seed, ANN);
            for (int i = 0; i < 12; i++) {
                List<Perk> more = r.take("Ann", Perks.BLIND_BARGAIN);
                never &= more.size() == 3 && !more.subList(1, 3).contains(Perks.BLIND_BARGAIN);
            }
            for (Perk p : Perks.all()) {
                fits &= r.count(p) <= p.max();
            }
        }
        check(never, "e2: it never gives another Blind Bargain");
        check(fits, "e2: nor more copies than allowed");
    }

    private static void saving() {
        PerkRun run = run(13, ANN, BEN);
        run.altarOffer();
        run.reroll(2);
        run.take("Ann", Perks.BLIND_BARGAIN);
        run.take("Ben", Perks.KEEN_STRIKES);
        PerkRun back = new PerkRun(run.seed(), run.altarNext(), run.rerollNext(), run.rerolls(), run.picks(),
                run.members());
        check(back.picks().equals(run.picks()) && back.members().equals(run.members()) && back.rerollPrice() == run.rerollPrice()
                && back.altarOffer().equals(run.altarOffer()) && back.reroll(3).equals(run.reroll(3)),
                "f1: a saved run goes on where it was");
        PerkRun old = new PerkRun(13, 5000, -3, 0, List.of(new PerkRun.Pick("no_longer_there", "Ann")),
                Map.of());
        check(old.altarOffer().size() == 3 && old.perksOf(ANN).size() == 1, "f2: an older list or an unknown perk is fine");
    }

    private static final StaffStats BASE = StaffTier.APPRENTICE.stats();

    private static ShotResult fire(ShotRules rules, String... ids) {
        List<SpellDef> deck = Stream.of(ids).map(Spells::get).toList();
        return Shot.fire(BASE, deck, WandState.START, 1000, 1, rules);
    }

    private static Mods first(List<String> perks, String... ids) {
        return fire(PerkShots.rules(perks, false, PerkShots.Moment.CALM), ids).emissions().getFirst().mods();
    }

    private static void shots() {
        String keen = Perks.KEEN_STRIKES.id();
        String echo = Perks.ECHOING_SPELLS.id();
        check(first(List.of(), "spark_bolt").equals(Mods.NONE), "g1: no perks, no change");
        check(near(first(List.of(keen, keen), "spark_bolt").critChance(), 0.20), "g2: two Keen Strikes, +20 points");
        check(near(first(List.of(keen), "double_spell", "spark_bolt", "spark_bolt").critChance(), 0.10),
                "g2: a multicast doesn't add to it");
        check(first(List.of(Perks.FORCEFUL_SPELLS.id()), "double_spell", "spark_bolt", "spark_bolt").knockback()
                == 2 * PerkShots.KNOCKBACK, "g3: Forceful Spells adds up in a multicast");
        Mods back = first(List.of(Perks.RETURNING_SPELLS.id()), "spark_bolt");
        check(back.returning() == PerkShots.RETURN_PULL && back.speedMult() == PerkShots.RETURN_SPEED
                && back.damageAdd() == PerkShots.RETURN_DAMAGE, "g4: Returning Spells");
        Mods ricochet = first(List.of(Perks.RICOCHET.id()), "spark_bolt");
        check(ricochet.bounces() == 3 && ricochet.lifetimeAdd() == 20, "g5: Ricochet");
        Mods mix = first(List.of(Perks.SWIFT_SPELLS.id(), Perks.SIGHTLINE.id(), Perks.STEADY_FOCUS.id()), "spark_bolt");
        check(near(mix.speedMult(), 1.75 * 1.4) && near(mix.spreadAddDeg(), -4.5) && near(mix.damageAdd(), 3.5),
                "g6: Swift Spells, Sightline and Steady Focus together");
        check(fire(PerkShots.rules(List.of(Perks.STEADY_FOCUS.id()), false, PerkShots.Moment.CALM), "spark_bolt", "spark_bolt").waitTicks()
                == fire(ShotRules.NONE, "spark_bolt", "spark_bolt").waitTicks() + 1, "g6: Steady Focus costs a tick");
        check(near(first(List.of(Perks.SEEKING_SPELLS.id()), "spark_bolt").homing(), PerkShots.HOMING)
                && first(List.of(Perks.SEEKING_SPELLS.id()), "spark_bolt").paths().contains(Path.SEEK_CLOSE), "g7: Seeking Spells");

        List<Emission> tails = fire(PerkShots.rules(List.of(echo, echo), false, PerkShots.Moment.CALM), "spark_bolt").emissions();
        List<Emission> heads = fire(PerkShots.rules(List.of(echo, echo), true, PerkShots.Moment.CALM), "spark_bolt").emissions();
        check(tails.size() == 1 && heads.size() == 3, "g8: two Echoing Spells fire one or three");
        check(PerkBody.damageTaken(List.of(), true, true) == 1.0
                && near(PerkBody.damageTaken(List.of(echo, echo), true, false), 1.5625)
                && PerkBody.damageTaken(List.of(echo, echo), false, true) == 1.0, "g8: +25% damage taken per copy");

        String fury = Perks.BRITTLE_FURY.id();
        String edge = Perks.DESPERATE_POWER.id();
        Mods rage = fire(PerkShots.rules(List.of(fury, edge), false, new PerkShots.Moment(true, false, false, 0.0)), "double_spell", "spark_bolt", "spark_bolt")
                .emissions().getFirst().mods();
        check(rage.damageMult() == 15.0, "g9: 5x and 3x multiply, once per shot and not per projectile");
        check(first(List.of(fury, edge), "spark_bolt").damageMult() == 5.0, "g9: no 3x while you are healthy");
        check(first(List.of(fury, fury), "spark_bolt").damageMult() == 25.0, "g9: a second Brittle Fury multiplies too");
        Mods payload = fire(PerkShots.rules(List.of(fury), false, PerkShots.Moment.CALM), "spark_bolt_trigger", "spark_bolt")
                .emissions().getFirst().payload().getFirst().mods();
        check(payload.damageMult() == 5.0, "g9: a trigger's payload gets it as well");
        String ray = Perks.SEARING_RAY.id();
        check(fire(PerkShots.rules(List.of(ray, ray), false, PerkShots.Moment.CALM), "spark_bolt", "spark_bolt").waitTicks()
                == fire(ShotRules.NONE, "spark_bolt", "spark_bolt").waitTicks() + PerkShots.RAY_DELAY,
                "g10: Searing Ray slows the staff, once however many copies");
    }

    private static void bombs() {
        check(Spells.all().stream().filter(PocketBombs::isBomb).allMatch(s -> s.limited() && s.bolt() != null)
                && PocketBombs.isBomb(Spells.BOMB) && !PocketBombs.isBomb(Spells.SPARK_BOLT) && !PocketBombs.isBomb(null),
                "p1: bombs to throw are projectiles with a number of uses");
        check(PocketBombs.usesAfter(Spells.BOMB, 3, false) == 2 && PocketBombs.usesAfter(Spells.BOMB, 0, false) == 0
                && PocketBombs.usesAfter(Spells.BOMB, 3, true) == (Spells.BOMB.staysLimited() ? 2 : 3),
                "p2: a throw costs a use, unless Endless Spells covers it");
        check(near(MatterRules.bloodHeals(MatterRules.GULP), 6.0) && near(MatterRules.bloodHeals(1), 0.75)
                && MatterRules.bloodHeals(0) == 0.0, "p3: blood heals by the eighth of a block");
        check(!MatterRules.sets(3) && MatterRules.sets(4) && MatterRules.sets(8), "p4: half a block of liquid sets, a film doesn't");
        List<String> belly = List.of(Perks.FULL_BELLY.id());
        List<String> drinker = List.of(Perks.FULL_BELLY.id(), Perks.BLOOD_DRINKER.id());
        check(BellyRules.damage(belly, 0.5) == 0.0 && near(BellyRules.damage(belly, 0.8), 6.0)
                && near(BellyRules.damage(belly, 1.0), 12.0) && BellyRules.damage(List.of(), 1.0) == 0.0,
                "q1: Full Belly adds damage from three fifths full");
        check(near(first(belly, "spark_bolt").damageAdd(), 0.0) && near(fire(PerkShots.rules(belly, false,
                new PerkShots.Moment(false, false, false, 0.0, 1.0)), "spark_bolt").emissions().getFirst().mods().damageAdd(), 12.0),
                "q1: and the shot gets it");
        check(BellyRules.starving(0.3, 100, 100) == 0.0 && near(BellyRules.starving(0.1, 100, 150), 1.0)
                && BellyRules.starving(0.0, 0.5, 150) == 0.0, "q2: starving hurts, but doesn't kill");
        check(BellyRules.fills(belly, Material.BLOOD) && !BellyRules.fills(belly, Material.WATER)
                && BellyRules.fills(List.of(), Material.WATER) && !BellyRules.fills(drinker, Material.BLOOD)
                && BellyRules.fills(drinker, Material.SLIME), "q3: only food fills a Full Belly, and blood no Blood Drinker");
        check(!BellyRules.feels(List.of(Perks.CAST_IRON_GUT.id()), Stomach.Effect.POISONED)
                && !BellyRules.feels(drinker, Stomach.Effect.SICK) && BellyRules.feels(drinker, Stomach.Effect.POISONED)
                && BellyRules.feels(belly, Stomach.Effect.SICK), "q4: who feels what they drank");
        check(AllyRules.rats(List.of(Perks.QUEASY_VERMIN.id(), Perks.VENGEFUL_VERMIN.id())) == 2, "q5: a rat perk like the others");
    }

    private static void foes() {
        check(FoeRules.barbs(100, 100) == 8.0 && FoeRules.barbs(0, 100) == 30.0 && near(FoeRules.barbs(50, 100), 19.0),
                "l1: Barbed Aura stings more the worse you are off");
        check(FoeRules.mood(2, 0) == -2 && FoeRules.mood(1, 1) == 0, "l2: discord and love cancel out");
        PerkRun run = new PerkRun(3);
        run.take("Ann", Perks.BURSTING_FOES);
        check(!run.canTake(Perks.BLASTPROOF), "l3: Bursting Foes makes Blastproof pointless");
        run.take("Ann", Perks.INSULATED);
        check(run.canTake(Perks.STORM_WITHIN), "l3: Storm Within is worth it with Insulated");
        PerkRun storm = new PerkRun(3);
        storm.take("Ann", Perks.STORM_WITHIN);
        check(!storm.canTake(Perks.INSULATED), "l3: but not the other way round");
        PerkShots.Moment close = new PerkShots.Moment(false, true, false, 0.0);
        String bold = Perks.BOLD_STRIKES.id();
        check(near(fire(PerkShots.rules(List.of(bold, bold), false, close), "spark_bolt").emissions().getFirst().mods().critChance(), 0.8)
                && first(List.of(bold), "spark_bolt").critChance() == 0.0, "l4: Bold Strikes only with an enemy close");
        check(near(fire(PerkShots.rules(List.of(), false, new PerkShots.Moment(false, false, true, 0.0)), "spark_bolt").emissions()
                .getFirst().mods().damageAdd(), PerkShots.FED_DAMAGE), "l5: a fed spirit makes shots stronger");
        check(near(PerkBody.damageTaken(List.of(Perks.WARDING_AURA.id()), true, false), 1.25)
                && near(PerkBody.damageTaken(List.of(Perks.SLIPSTREAM.id()), false, true), 1.33)
                && near(PerkBody.damageTaken(List.of(Perks.LASHING_GRUDGE.id()), true, false), 0.75)
                && near(PerkBody.damageTaken(List.of(Perks.RETURN_TO_SENDER.id()), false, true), 0.8)
                && PerkBody.damageTaken(List.of(Perks.WARDING_AURA.id(), Perks.SLIPSTREAM.id()), false, false) == 1.0,
                "l6: what they do to the damage you take");
    }

    private static void matter() {
        String clean = Perks.SPOTLESS_GUARD.id();
        check(MatterRules.spotless(List.of()) == 1.0 && MatterRules.spotless(List.of(clean, clean)) == 0.25,
                "n1: every Spotless Guard halves");
        check(MatterRules.veins(List.of()) == null && MatterRules.veins(List.of(Perks.OIL_VEINS.id(), Perks.OOZE_VEINS.id(),
                Perks.FLEET_FEET.id())) == Perks.OOZE_VEINS, "n2: the last veins count");
        check(MatterRules.bleeds(false, 0) == 1.0 && MatterRules.bleeds(true, 0) == 3.0 && MatterRules.bleeds(false, 1) == 5.0
                && MatterRules.bleeds(false, 99) == 125.0, "n3: how much comes out of a wound");
        check(PerkBody.maximum(100, List.of(Perks.BLOOD_DRINKER.id())) == 75.0
                && PerkBody.maximum(100, List.of(Perks.BLOOD_DRINKER.id(), Perks.BRITTLE_FURY.id())) == 50.0,
                "n4: Blood Drinker costs a quarter of the maximum");
        check(near(PerkBody.gravity(List.of(Perks.FUME_VEINS.id())), 0.75) && PerkBody.gravity(List.of()) == 1.0,
                "n5: Fume Veins fall softly");
        check(near(MatterRules.harvest(100), 150.0), "n6: Harvest gives three times the charge on top");
        PerkRun run = new PerkRun(5);
        run.take("Ann", Perks.OIL_VEINS);
        run.take("Ann", Perks.FUME_VEINS);
        check(!run.canTake(Perks.FIREPROOF) && !run.canTake(Perks.BLIGHTPROOF) && run.canTake(Perks.BLASTPROOF),
                "n7: a protection that came with another perk isn't offered");
        check(near(fire(PerkShots.rules(List.of(), false, new PerkShots.Moment(false, false, false, 0.05)), "spark_bolt")
                .emissions().getFirst().mods().critChance(), 0.05), "n8: blood on the caster");
    }

    private static void wards() {
        check(near(WardRules.nearest(3, 1, 0, -4, 0, 0), 1.0) && near(WardRules.nearest(3, 0, 0, -1, 0, 0), 2.0)
                && near(WardRules.nearest(3, 0, 0, 1, 0, 0), 3.0) && near(WardRules.nearest(0, 2, 0, 0, 0, 0), 2.0),
                "m1: how near a shot comes within a tick");
        check(WardRules.auraPush(5, 1) == 0.0 && WardRules.auraPush(1, 1) > WardRules.auraPush(4, 1)
                && near(WardRules.auraPush(2, 3), 3 * WardRules.auraPush(2, 1)), "m2: Warding Aura pushes harder up close, and per copy");
        check(WardRules.gazePush(2, 0.9, 1) == 0.0 && near(WardRules.gazePush(2, 1.0, 1), 2.5 * WardRules.auraPush(2, 1)),
                "m3: Warding Gaze is stronger, and only straight ahead");
        check(near(WardRules.slow(1), 0.88) && WardRules.slow(9) == 0.7, "m4: Thick Air has a limit");
        check(WardRules.behind(-1.0) && !WardRules.behind(0.0) && !WardRules.behind(1.0), "m5: what is behind you");
        check(near(WardRules.phaseChance(1), 0.875) && WardRules.phaseChance(2) > 0.98, "m6: Slipstream");
        WardRules.Bubble bubble = new WardRules.Bubble();
        check(bubble.stops(2.0, 7, 1) == -1 && bubble.stops(1.0, 7, 1) == 0 && bubble.stops(1.0, 7, 1) == 0
                && bubble.stops(1.0, 7, 1) == 0 && bubble.stops(1.0, 7, 1) == -1, "m7: a bubble stops three pellets, not four");
        check(bubble.stops(1.5, 7, 2) == 1, "m7: a second layer is wider and has its own charge");
        for (int i = 0; i < 99; i++) {
            bubble.tick();
        }
        check(bubble.stops(1.0, 7, 1) == -1, "m8: a broken bubble waits until it is full");
        bubble.tick();
        bubble.tick();
        check(bubble.stops(1.0, 7, 1) == 0, "m8: and then works again");
    }

    private static void gold() {
        check(GoldTuning.touched(10, 0) == 10 && GoldTuning.touched(10, 3) == 80, "k1: every Golden Touch doubles a nugget");
        check(GoldTuning.touched(200_000, 40) == Integer.MAX_VALUE, "k1: without running over");
        check(GoldTuning.trickFactor(2, 0) == 2 && GoldTuning.trickFactor(2, 1) == 4 && GoldTuning.trickFactor(2, 2) == 8,
                "k2: a trick kill pays 2x, 4x, 8x");
        check(GoldTuning.lureRange(1) == 7.0 && GoldTuning.lureRange(6) == 19.5, "k3: how far Gold Lure reaches");
        check(near(GoldTuning.burstRadius(10, 1), 1.8) && GoldTuning.burstRadius(1000, 1) > 2.5
                && GoldTuning.burstRadius(Integer.MAX_VALUE, 6) < 5.4, "k4: Volatile Gold bursts wider when worth more, up to a limit");
        check(near(GoldTuning.burstDamage(10, 3), 40.0), "k4: and harder with every copy");
        check(new PerkRun(1).rerollPrice() == PerkRun.REROLL_BASE_PRICE, "k5: the first reroll");
    }

    private static void staves() {
        RandomGenerator random = new SplittableRandom(5);
        StaffStats slow = StaffTier.APPRENTICE.stats();
        StaffStats fast = StaffTier.CELESTIAL.stats();
        boolean more = true;
        boolean charge = true;
        boolean roomy = true;
        for (int i = 0; i < SEEDS; i++) {
            StaffStats well = StaffTuning.deepWell(slow, random);
            more &= well.manaMax() >= slow.manaMax() + 100 && well.manaMax() <= slow.manaMax() + 500
                    && well.capacity() == slow.capacity() / 2 && well.castDelayTicks() == slow.castDelayTicks();
            charge &= well.manaChargePerSec() >= 2 * slow.manaChargePerSec() - 1
                    && StaffTuning.deepWell(fast, random).manaChargePerSec() <= fast.manaChargePerSec() + 250;
            int slots = StaffTuning.roomy(slow, random).capacity() - slow.capacity();
            roomy &= slots >= 1 && slots <= 3;
        }
        check(more, "i1: Deep Well adds 100 to 500 mana and halves the slots, nothing else");
        check(charge, "i1: and charges at least twice as fast, a fast staff by a fixed amount");
        check(StaffTuning.deepWell(slow.withCapacity(1), random).capacity() == 1, "i1: one slot always stays");
        check(roomy && StaffTuning.roomy(slow.withCapacity(StaffStats.MAX_CAPACITY), random).capacity()
                == StaffStats.MAX_CAPACITY, "i2: Roomy Staves adds 1 to 3 slots, up to the most a staff can have");
        StaffStats brisk = StaffTuning.brisk(slow.withDelays(10, 40));
        check(brisk.castDelayTicks() == 7 && brisk.rechargeTicks() == 30
                && brisk.manaChargePerSec() == slow.manaChargePerSec() + 25, "i3: Brisk Staves");
        check(StaffTuning.brisk(slow.withDelays(0, 0)).castDelayTicks() < 0, "i3: waits can go below zero");

        int favourites = 0;
        int projectiles = 0;
        boolean plain = true;
        for (int i = 0; i < 4000; i++) {
            SpellDef s = StaffTuning.constantSpell(random);
            favourites += StaffTuning.FAVOURITES.contains(s) ? 1 : 0;
            projectiles += s.kind() == SpellKind.PROJECTILE ? 1 : 0;
            plain &= s.addedTrigger() == TriggerKind.NONE && s.kind() != SpellKind.MULTICAST;
        }
        check(favourites > 2000 && projectiles > 120 && projectiles < 400,
                "i4: Constant Spell is mostly a modifier that suits any staff: " + favourites + ", " + projectiles);
        check(plain, "i4: never a multicast or an added trigger");
    }

    private static void allies() {
        String kin = Perks.VENGEFUL_VERMIN.id();
        String plague = Perks.TEEMING_CARCASSES.id();
        check(AllyRules.rats(List.of(kin, plague, plague)) == 3 && AllyRules.rolls(1) == 2
                && AllyRules.rolls(100) == AllyRules.rolls(50), "o1: every rat perk is one more throw of the dice, up to a limit");
        List<String> rats = List.of(kin, plague, plague);
        check(near(AllyRules.speed(rats), 0.15) && AllyRules.speed(rats.subList(0, 2)) == 0.0, "o2: three rat perks make you faster");
        String legs = Perks.MANY_LEGS.id();
        String longs = Perks.LONG_LEGS.id();
        check(near(AllyRules.speed(List.of(legs)), 0.25) && near(AllyRules.speed(List.of(legs, longs)), 0.25),
                "o3: legs make you faster once");
        check(AllyRules.legs(0) == 0 && AllyRules.legs(1) == 4 && AllyRules.legs(3) == 8
                && AllyRules.legReach(2) > AllyRules.legReach(1) && AllyRules.legDamage(2) > AllyRules.legDamage(1),
                "o3: more copies are more legs that reach further and hit harder");
        List<String> garden = List.of(Perks.SPROUTING_DEAD.id(), Perks.OOZE_GARDEN.id(), Perks.RESTLESS_SPORES.id());
        check(near(PerkBody.damageTaken(garden, false, true), 0.9) && PerkBody.damageTaken(garden.subList(0, 2), false, true) == 1.0
                && PerkBody.damageTaken(garden, false, false) == 1.0, "o4: three sprout perks take a tenth off explosions");
        List<String> good = List.of(Perks.COMMON_CAUSE.id(), Perks.LAST_THREAD.id(), PerkRun.SPENT_WIND);
        List<String> bad = List.of(Perks.RED_TIDE.id(), Perks.BLOOD_DRINKER.id(), Perks.SOWN_DISCORD.id());
        check(AllyRules.halo(good) == 1 && AllyRules.halo(bad) == -1 && AllyRules.halo(List.of()) == 0
                && AllyRules.halo(List.of(good.get(0), good.get(1), good.get(2), bad.get(0))) == 0, "o5: three good or three cruel ones");
        check(AllyRules.halo(List.of(good.get(0), good.get(1), Perks.QUIET_HEAVENS.id())) == 1 && Perks.QUIET_HEAVENS.worldwide(),
                "o5: peace with the gods is a good one, and holds for the run");
        List<String> ghosts = List.of(Perks.COPYCAT_SPIRIT.id(), Perks.FAMISHED_SPIRIT.id(), Perks.RESTLESS_DEAD.id());
        String copycat = Perks.COPYCAT_SPIRIT.id();
        check(AllyRules.haunted(ghosts) && !AllyRules.haunted(List.of(copycat, copycat, copycat))
                && near(AllyRules.flightRefill(ghosts), 1.15) && AllyRules.flightRefill(List.of()) == 1.0, "o5: three different ghosts");
        check(AllyRules.smallShot(0) == 0 && AllyRules.smallShot(25) == 1 && AllyRules.smallShot(100) == 3 && AllyRules.smallShots(199) == 1
                && AllyRules.smallShot(200) == 1 && AllyRules.smallShots(200) == 3 && AllyRules.smallShots(1600) == 6
                && AllyRules.smallShot(1.0e9) == 3, "o5: the small spirit gets angrier the more health is gone");
        check(AllyRules.hasTail(List.of(Perks.VENGEFUL_VERMIN.id(), Perks.TEEMING_CARCASSES.id(), Perks.TEEMING_CARCASSES.id()))
                && !AllyRules.hasTail(List.of(Perks.VENGEFUL_VERMIN.id())), "o5: a tail for three rat perks, copies too");
        check(AllyRules.hasHat(List.of(Perks.SPROUTING_DEAD.id(), Perks.OOZE_GARDEN.id(), Perks.RESTLESS_SPORES.id()))
                && !AllyRules.hasHat(ghosts), "o5: a hat for three different sprout perks");
        check(AllyRules.fire(good) == 0.9 && AllyRules.fire(bad) == 0.9 && AllyRules.fire(List.of()) == 1.0, "o5: take a tenth off fire");
        boolean falls = true;
        for (int i = 1; i < 7; i++) {
            falls &= AllyRules.firstShots(i, false) >= AllyRules.firstShots(i + 1, false) && AllyRules.firstShots(i, true) > AllyRules.firstShots(i, false);
        }
        check(falls && AllyRules.firstShots(7, false) > 0 && AllyRules.firstShots(8, true) == 0 && AllyRules.firstShots(0, true) == 0,
                "o6: First Impressions: seven shots, each heals less, a shuffling staff more");

        ShotRules braced = PerkShots.rules(List.of(Perks.BRACED_STANCE.id()), false, PerkShots.Moment.CALM);
        double push = braced.perProjectile().apply(Mods.NONE.addRecoil(0.7)).recoil();
        check(push > 0 && push < 0.35 && braced.perProjectile().apply(Mods.NONE.addRecoil(0.05)).recoil() == 0
                && braced.perProjectile().apply(Mods.NONE).recoil() == 0, "o7: Braced Stance takes most of the push, and never pulls");
        check(braced.perProjectile().apply(Mods.NONE).speedMult() < 1.0, "o7: and slows the bolt");
        check(PerkShots.rules(List.of(Perks.STEADY_FOCUS.id()), false, PerkShots.Moment.CALM).perProjectile()
                .apply(Mods.NONE).recoil() > 0, "o7: Steady Focus kicks back");

        PerkRun run = run(5, ANN);
        for (Perk p : Perks.all()) {
            if (p != Perks.LONG_LEGS && p != Perks.WIDER_CHOICE && p != Perks.BLIND_BARGAIN && p.max() < Perk.NO_MAX) {
                while (run.canTake(p)) {
                    run.take("Ann", p);
                }
            }
        }
        check(run.altarOffer().stream().noneMatch(p -> p == Perks.LONG_LEGS), "o8: no Long Legs while something else is left");
        check(run.take("Ann", Perks.LONG_LEGS).size() == 1, "o8: but they can be taken");
    }

    private static void flight() {
        String far = Perks.LONG_FLIGHT.id();
        String fast = Perks.HASTY_FLIGHT.id();
        check(PerkBody.flightTime(List.of()) == 1.0 && PerkBody.flightTime(List.of(far)) == 2.0
                && PerkBody.flightTime(List.of(far, far)) == 4.0, "j1: every Long Flight doubles the time");
        check(PerkBody.flightSpeed(List.of(fast)) == 1.6 && PerkBody.gravity(List.of(fast)) == 1.4
                && PerkBody.gravity(List.of(fast, fast, fast)) == 1.7, "j2: Hasty Flight, with a limit on the weight");
        check(PerkBody.wakeDamage(2) == 2 * PerkBody.wakeDamage(1), "j3: more Stinging Wakes sting harder");
    }

    private static void body() {
        List<String> none = List.of();
        List<String> fury = List.of(Perks.BRITTLE_FURY.id());
        check(PerkBody.maximum(225, none) == 225 && PerkBody.maximum(225, fury) == 50 && PerkBody.maximum(20, fury) == 20,
                "h1: Brittle Fury caps the maximum at 50");
        check(PerkBody.nearlyDead(24.9, 100) && !PerkBody.nearlyDead(25, 100), "h2: nearly dead below 25 points");
        check(PerkBody.nearlyDead(49, 200) && !PerkBody.nearlyDead(50, 200), "h2: or below a quarter of the maximum");
        List<String> blink = List.of(Perks.STARTLED_BLINK.id());
        String fuse = Perks.SHORT_FUSE.id();
        check(near(PerkBody.damageTaken(blink, false, false), 0.8), "h3: Startled Blink takes a fifth off everything");
        check(near(PerkBody.damageTaken(List.of(fuse, fuse), false, true), 0.5625)
                && PerkBody.damageTaken(List.of(fuse), true, false) == 1.0, "h3: Short Fuse only off explosions, per copy");
        List<String> thread = List.of(Perks.LAST_THREAD.id());
        check(PerkBody.threadHolds(thread, 1.5) && !PerkBody.threadHolds(thread, 1.0) && !PerkBody.threadHolds(none, 80),
                "h4: Last Thread holds from above 1 health");
        check(PerkBody.rayLength(3) > PerkBody.rayLength(1) && PerkBody.rayDamage(3) > PerkBody.rayDamage(1),
                "h5: more Searing Rays reach further and burn hotter");

        PerkRun run = run(21, ANN, BEN);
        run.take("Ann", Perks.SECOND_WIND);
        run.take("Ann", Perks.SECOND_WIND);
        check(run.useSecondWind(ANN) && run.perksOf(ANN).equals(List.of(PerkRun.SPENT_WIND, Perks.SECOND_WIND.id())),
                "h6: a used Second Wind stays in the list, spent");
        check(run.useSecondWind(ANN) && !run.useSecondWind(ANN), "h6: one life per copy");
        check(run.useSecondWind(BEN) && run.useSecondWind(BEN) && !run.useSecondWind(BEN), "h6: for each player");
        run.take("Ann", Perks.STOUT_HEART);
        run.gainHealth(ANN, 0.5);
        run.gainHealth(ANN, 0.75);
        check(run.healthGained(ANN) == 1.25 && run.healthGained(BEN) == 0.0, "h7: health gained adds up per player");
        PerkRun back = new PerkRun(run.seed(), 0, 0, 0, run.picks(), run.members());
        check(back.healthGained(ANN) == 1.25, "h7: and is saved");
        run.remove(Perks.STOUT_HEART);
        check(run.healthGained(ANN) == 0.0, "h7: and goes with the perk");
    }
}
