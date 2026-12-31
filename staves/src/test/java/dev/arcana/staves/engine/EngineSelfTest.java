package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plain-Java checks for the spell engine. No JUnit, no Minecraft.
 * Run from the repo root (any JDK 21+):
 *   javac -d /tmp/arcana-out staves/src/main/java/dev/arcana/staves/engine/*.java \
 *         staves/src/test/java/dev/arcana/staves/engine/EngineSelfTest.java
 *   java -cp /tmp/arcana-out dev.arcana.staves.engine.EngineSelfTest
 */
public final class EngineSelfTest {
    private static int checks = 0;
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    /** The crystal's colour from the row (CrystalColour). */
    private static void crystalColours() {
        int top = CrystalColour.RAMP - 1;
        // Nothing with a colour in the row: keep the tier's own.
        check(CrystalColour.ramp(Spells.deck(List.of())) == null, "colour: an empty row has no gradient");
        check(CrystalColour.ramp(Spells.deck(List.of("", "", ""))) == null, "colour: empty slots have no gradient");
        check(CrystalColour.ramp(Spells.deck(List.of("damage_plus", "double_spell", "homing"))) == null,
                "colour: modifiers and multicasts alone have no gradient");
        // One type: its own two shades, bottom to top.
        int[] fire = CrystalColour.ramp(Spells.deck(List.of("fire_bolt")));
        check(fire.length == CrystalColour.RAMP && fire[0] == CrystalColour.Type.FIRE.at(0)
                && fire[top] == CrystalColour.Type.FIRE.at(1), "colour: one fire bolt is fire from bottom to top");
        check(java.util.Arrays.equals(fire, CrystalColour.ramp(Spells.deck(
                List.of("damage_plus", "fire_bolt", "", "double_spell", "fire_bolt_trigger", "bomb")))),
                "colour: neutral spells, empty slots and more of the same type change nothing");
        check(java.util.Arrays.equals(fire, CrystalColour.ramp(Spells.deck(List.of("fire_trail")))),
                "colour: a modifier that adds fire counts as fire");
        // Two types: the common one at the bottom, each filling its share of the height.
        List<SpellDef> threeToOne = Spells.deck(List.of("arcane_orb", "spark_bolt", "spark_bolt_timer", "spark_bolt"));
        List<CrystalColour.Share> shares = CrystalColour.shares(threeToOne);
        check(shares.size() == 2 && shares.get(0).type() == CrystalColour.Type.SPARK
                && Math.abs(shares.get(0).weight() - 0.75) < 1e-9
                && shares.get(1).type() == CrystalColour.Type.ARCANE
                && Math.abs(shares.get(1).weight() - 0.25) < 1e-9, "colour: 3 sparks and 1 arcane are 75% and 25%");
        int[] mixed = CrystalColour.ramp(threeToOne);
        check(mixed[0] == CrystalColour.Type.SPARK.at(0) && mixed[top / 2] == CrystalColour.Type.SPARK.at(0.5)
                && mixed[top] == CrystalColour.Type.ARCANE.at(1), "colour: spark up to the middle, arcane at the tip");
        check(mixed[top * 3 / 4] == CrystalColour.mix(CrystalColour.Type.SPARK.at(0.75),
                CrystalColour.Type.ARCANE.at(0.75), 0.5), "colour: an even blend on the line between the shares");
        // Ties stay in row order.
        check(CrystalColour.shares(Spells.deck(List.of("teleport_bolt", "fire_bolt"))).get(0).type()
                == CrystalColour.Type.VOID, "colour: a tie goes to the spell that comes first");
        // Only the main types show, and their shares fill the crystal.
        List<CrystalColour.Share> many = CrystalColour.shares(Spells.deck(List.of("digging_bolt", "fire_bolt",
                "fire_bolt", "spark_bolt", "spark_bolt", "arcane_orb", "arcane_orb", "arcane_orb")));
        check(many.size() == CrystalColour.MAIN_TYPES && many.get(0).type() == CrystalColour.Type.ARCANE
                && many.stream().noneMatch(s -> s.type() == CrystalColour.Type.EARTH),
                "colour: the rarest of four types is left out");
        check(Math.abs(many.stream().mapToDouble(CrystalColour.Share::weight).sum() - 1) < 1e-9,
                "colour: the shares add up to the whole crystal");
        // Every projectile in the game has a colour, and no neighbouring colours in a ramp jump.
        check(Spells.all().stream().filter(d -> d.kind() == SpellKind.PROJECTILE)
                .allMatch(d -> CrystalColour.typeOf(d) != null), "colour: every projectile has a type");
        int jump = 0;
        for (int i = 0; i < top; i++) {
            for (int shift = 0; shift <= 16; shift += 8) {
                jump = Math.max(jump, Math.abs((mixed[i] >> shift & 0xFF) - (mixed[i + 1] >> shift & 0xFF)));
            }
        }
        check(jump <= 40, "colour: a smooth gradient, biggest step " + jump);
        // A blend is never darker than the darker of the two.
        int half = CrystalColour.mix(0xFF0000, 0x0000FF, 0.5);
        check((half >> 16 & 0xFF) > 170 && (half & 0xFF) > 170, "colour: red and blue meet in a bright purple");
        // Metal that follows the crystal: the same rule in calmer shades.
        check(CrystalColour.metalRamp(Spells.deck(List.of("", "damage_plus"))) == null,
                "colour: metal keeps its own colour when the crystal does");
        int[] metal = CrystalColour.metalRamp(threeToOne);
        check(metal.length == CrystalColour.RAMP && metal[0] == CrystalColour.Type.SPARK.metalAt(0)
                && metal[top / 2] == CrystalColour.Type.SPARK.metalAt(0.5)
                && metal[top] == CrystalColour.Type.ARCANE.metalAt(1), "colour: metal has the crystal's types in its places");
        for (CrystalColour.Type type : CrystalColour.Type.values()) {
            check(type == CrystalColour.Type.LIGHT // nearly colourless already
                            || spread(type.metalAt(0)) + spread(type.metalAt(1)) < spread(type.at(0)) + spread(type.at(1)),
                    "colour: " + type + " is calmer on metal than in the crystal");
        }
        // Fire's two ends stay easy to tell apart on metal: the bottom is clearly redder.
        int low = CrystalColour.Type.FIRE.metalAt(0), high = CrystalColour.Type.FIRE.metalAt(1);
        check((high >> 8 & 0xFF) - (low >> 8 & 0xFF) >= 60, "colour: fire on metal runs from red to orange");
    }

    /** The stats of one staff: what a staff can have of its own, and what each does to a shot. */
    private static void staffStats() {
        StaffStats plain = new StaffStats(8, 100, 20, 10, 30, 4.0);
        check(plain.spellsPerCast() == 1 && !plain.shuffle() && plain.speedMult() == 1.0,
                "stats: without saying so, one spell per cast, in order, at normal speed");
        for (StaffTier tier : StaffTier.values()) {
            check(tier.stats().spellsPerCast() == 1 && !tier.stats().shuffle() && tier.stats().speedMult() == 1.0,
                    "stats: " + tier + " keeps the rules it had");
        }
        // Each change leaves the other numbers alone.
        StaffStats all = plain.withCapacity(5).withMana(200, 40).withDelays(3, 12).withSpread(1.5).withSpellsPerCast(2)
                .withShuffle(true).withSpeed(1.2);
        check(all.equals(new StaffStats(5, 200, 40, 3, 12, 1.5, 2, true, 1.2)), "stats: every change sticks: " + all);
        // Nonsense is brought into range, so a hand-edited item can't break the engine.
        StaffStats odd = new StaffStats(99, -5, -1, -4, -9, -3.0, 0, false, 0.0);
        check(odd.capacity() == StaffStats.MAX_CAPACITY && odd.manaMax() == 1.0 && odd.manaChargePerSec() == 0.0
                && odd.spellsPerCast() == 1 && odd.speedMult() == 1.0, "stats: impossible numbers are clamped: " + odd);
        check(odd.castDelayTicks() == -4 && odd.rechargeTicks() == -9 && odd.spreadDeg() == -3.0,
                "stats: delays and spread may be below zero, as in Noita");

        // Spells per cast come from the staff.
        List<SpellDef> three = deck("spark_bolt", "fire_bolt", "arcane_orb");
        ShotResult two = Shot.fire(BASE.withSpellsPerCast(2), three, WandState.START, 100);
        check(two.emissions().size() == 2 && two.next().pos() == 2, "stats: a staff that casts 2 fires both at once");
        ShotResult rest = Shot.fire(BASE.withSpellsPerCast(2), three, two.next(), 100);
        check(rest.emissions().size() == 1 && rest.reloaded(), "stats: with one spell left it fires one and recharges");
        // A delay below zero makes up for slow spells, but a wait is never below zero.
        ShotResult slow = Shot.fire(BASE.withDelays(-4, 30), deck("arcane_orb", "spark_bolt"), WandState.START, 100);
        check(slow.waitTicks() == 2, "stats: -4 and the orb's +6 is 2 ticks, got " + slow.waitTicks());
        ShotResult quick = Shot.fire(BASE.withDelays(-4, -9), deck("spark_bolt"), WandState.START, 100);
        check(quick.reloaded() && quick.waitTicks() == 0, "stats: never less than no wait, got " + quick.waitTicks());
        // The staff's speed reaches what it fires, on top of modifiers, and not the payload of a trigger.
        Emission fast = Shot.fire(BASE.withSpeed(1.2), deck("speed_up", "spark_bolt_trigger", "spark_bolt"),
                WandState.START, 100).emissions().get(0);
        check(Math.abs(fast.mods().speedMult() - 2.4) < 1e-9 && fast.payload().get(0).mods().speedMult() == 1.0,
                "stats: speed 1.2 with Speed Up is 2.4, and 1 for the payload");
    }

    /** Ids of what the staff fires, shot by shot, over one pass; the state after it goes into {@code end[0]}. */
    private static List<String> pass(Loadout staff, WandState from, WandState[] end) {
        List<String> ids = new ArrayList<>();
        WandState state = from;
        for (int guard = 0; guard < 50; guard++) {
            ShotResult res = Shot.fire(staff, state, 1000, ShotRules.NONE);
            res.emissions().forEach(e -> ids.add(e.spell().id()));
            state = res.next();
            if (res.reloaded()) {
                break;
            }
        }
        end[0] = state;
        return ids;
    }

    /** Shuffle staves (Noita: order_deck shuffles the deck on every recharge, and whenever a draw refills it). */
    private static void shuffle() {
        List<SpellDef> row = deck("spark_bolt", "fire_bolt", "arcane_orb", "magic_arrow", "bomb");
        List<String> ids = row.stream().map(SpellDef::id).toList();
        Loadout staff = new Loadout(BASE.withShuffle(true), row);
        WandState[] end = new WandState[1];

        // Every pass casts each spell once, in an order that keeps changing.
        WandState state = new WandState(0, 0, 42);
        java.util.Set<List<String>> orders = new java.util.HashSet<>();
        java.util.Map<String, Integer> first = new java.util.TreeMap<>();
        boolean onceEach = true;
        for (int i = 0; i < 2000; i++) {
            List<String> cast = pass(staff, state, end);
            onceEach &= cast.stream().sorted().toList().equals(ids.stream().sorted().toList());
            orders.add(cast);
            first.merge(cast.get(0), 1, Integer::sum);
            state = end[0];
        }
        check(onceEach, "shuffle: every pass casts each spell exactly once");
        check(orders.size() == 120, "shuffle: all 120 orders of five spells turn up, got " + orders.size());
        check(first.size() == 5 && first.values().stream().allMatch(n -> n > 330 && n < 470),
                "shuffle: each spell comes first about as often: " + first);

        // The same seed gives the same pass, so the client's aim preview shows what the server will fire.
        check(pass(staff, new WandState(0, 0, 7), end).equals(pass(staff, new WandState(0, 0, 7), end)),
                "shuffle: a pass follows from its seed");
        ShotResult one = Shot.fire(staff, new WandState(0, 0, 7), 1000, ShotRules.NONE);
        check(one.next().seed() == 7 && one.next().pos() == 1, "shuffle: the order holds until the pass is over");
        check(staff.next(new WandState(0, 0, 7)) == one.castSlots().get(0),
                "shuffle: the engine can tell what comes next");
        check(end[0].seed() != 7 && end[0].seed() != 0 && end[0].pos() == 0, "shuffle: a recharge deals a new order");

        // A staff that doesn't shuffle ignores the seed.
        Loadout plain = new Loadout(BASE, row);
        check(pass(plain, new WandState(0, 0, 7), end).equals(ids) && end[0].seed() == 7,
                "shuffle: without it the row is cast left to right");

        // A modifier that comes up last wraps to a spell of this pass, a random one, and never to itself.
        Loadout mod = new Loadout(BASE.withShuffle(true), deck("spark_bolt", "fire_bolt", "damage_plus"));
        java.util.Set<String> wrappedTo = new java.util.TreeSet<>();
        boolean ok = true;
        for (long seed = 1; seed <= 200; seed++) {
            if (!mod.order(new WandState(0, 0, seed)).get(2).equals(2)) {
                continue; // the modifier isn't last in this pass
            }
            WandState at = new WandState(2, 0, seed);
            ShotResult res = Shot.fire(mod, at, 1000, ShotRules.NONE);
            ok &= res.emissions().size() == 1 && res.emissions().get(0).mods().damageAdd() == 3.0 && res.reloaded();
            wrappedTo.add(res.emissions().get(0).spell().id());
        }
        check(ok && wrappedTo.equals(java.util.Set.of("spark_bolt", "fire_bolt")),
                "shuffle: a wrap brings the used spells back shuffled: " + wrappedTo);

        // Skipping for mana and a stale position work as on any staff.
        ShotResult poor = Shot.fire(new Loadout(BASE.withShuffle(true), deck("arcane_orb", "spark_bolt")),
                new WandState(0, 0, 3), 10, ShotRules.NONE);
        check(poor.emissions().size() == 1 && poor.emissions().get(0).spell() == Spells.SPARK_BOLT,
                "shuffle: what you can't afford is skipped, wherever it comes");
        ShotResult stale = Shot.fire(staff, new WandState(9, 5, 7), 1000, ShotRules.NONE);
        check(stale.castSlots().equals(one.castSlots()), "shuffle: a position past the end starts the pass over");
    }

    private static ShotResult fireAlways(String always, double mana, WandState from, String... row) {
        return Shot.fire(new Loadout(BASE, deck(row), deck(always.split(","))), from, mana, ShotRules.NONE);
    }

    private static List<String> ids(ShotResult res) {
        return res.emissions().stream().map(e -> e.spell().id()).toList();
    }

    /** Always-cast spells (Noita: _play_permanent_card, and the playing_permanent_card rule in draw_actions). */
    private static void alwaysCast() {
        // A projectile is fired along with every shot, for free and without taking the row's turn.
        ShotResult s = fireAlways("arcane_orb", 5, WandState.START, "spark_bolt", "fire_bolt");
        check(ids(s).equals(List.of("arcane_orb", "spark_bolt")), "always: orb and first spell, got " + ids(s));
        check(s.manaSpent() == 5 && s.fizzles() == 0, "always: the orb is free, spent " + s.manaSpent());
        check(s.castSlots().equals(List.of(0)) && s.next().pos() == 1, "always: the row goes on as usual");
        check(s.waitTicks() == 10 + 6, "always: its cast delay counts, got " + s.waitTicks());
        ShotResult s2 = fireAlways("arcane_orb", 100, s.next(), "spark_bolt", "fire_bolt");
        check(ids(s2).equals(List.of("arcane_orb", "fire_bolt")) && s2.reloaded(), "always: with the second shot too");

        // A modifier changes the whole shot but doesn't draw a spell of its own.
        ShotResult m = fireAlways("damage_plus", 100, WandState.START, "spark_bolt", "fire_bolt");
        check(ids(m).equals(List.of("spark_bolt")) && m.emissions().get(0).mods().damageAdd() == 3.0
                && m.next().pos() == 1, "always: a modifier powers one spell up, not two");
        ShotResult many = fireAlways("damage_plus,damage_plus,speed_up", 100, WandState.START, "spark_bolt");
        check(many.emissions().get(0).mods().damageAdd() == 6.0 && many.emissions().get(0).mods().speedMult() == 2.0,
                "always: several add up");
        // Not the payload of a trigger: that is a shot of its own.
        Emission t = fireAlways("damage_plus", 100, WandState.START, "spark_bolt_trigger", "fire_bolt")
                .emissions().get(0);
        check(t.mods().damageAdd() == 3.0 && t.payload().get(0).mods().damageAdd() == 0.0,
                "always: a payload is left alone");

        // A trigger gets no payload, a multicast draws its spells, and a modifier it draws doesn't draw another.
        ShotResult trig = fireAlways("spark_bolt_trigger", 100, WandState.START, "fire_bolt", "spark_bolt");
        check(ids(trig).equals(List.of("spark_bolt_trigger", "fire_bolt"))
                && trig.emissions().get(0).payload().isEmpty(), "always: a trigger has no payload");
        ShotResult multi = fireAlways("double_spell", 100, WandState.START, "spark_bolt", "fire_bolt", "arcane_orb",
                "bomb");
        check(ids(multi).equals(List.of("spark_bolt", "fire_bolt", "arcane_orb")) && multi.next().pos() == 3,
                "always: a double spell adds two spells to the shot's own: " + ids(multi));
        ShotResult odd = fireAlways("double_spell", 100, WandState.START, "damage_plus", "spark_bolt", "fire_bolt",
                "arcane_orb");
        check(ids(odd).equals(List.of("spark_bolt", "fire_bolt")) && odd.next().pos() == 3,
                "always: a modifier drawn by it uses up one of the two: " + ids(odd));

        // Mana, recharge and a reset of the cast delay.
        ShotResult gift = fireAlways("add_mana", 0, WandState.START, "spark_bolt", "spark_bolt");
        check(gift.emissions().size() == 1 && gift.manaLeft() == 25, "always: Add Mana gives its 30, got "
                + gift.manaLeft());
        ShotResult saw = fireAlways("chainsaw", 100, WandState.START, "spark_bolt", "spark_bolt");
        check(saw.waitTicks() == 0 && saw.next().rechargeAcc() == -4,
                "always: a chainsaw resets the delay and its recharge change adds up");

        // Nothing else on the staff: it still fires, and recharges after every shot.
        ShotResult alone = Shot.fire(new Loadout(BASE, List.of(), deck("spark_bolt")), WandState.START, 0,
                ShotRules.NONE);
        check(ids(alone).equals(List.of("spark_bolt")) && alone.reloaded() && alone.waitTicks() == 30,
                "always: a staff with only that recharges after each shot");
        check(!new Loadout(BASE, List.of()).canFire() && new Loadout(BASE, List.of(), deck("spark_bolt")).canFire(),
                "always: such a staff isn't empty");

        // Perks see it like any projectile: a change per projectile counts it, and a repeat repeats it.
        ShotRules perks = new ShotRules(Mods.NONE, x -> x.addKnockback(0.5), 0, 1);
        ShotResult p = Shot.fire(new Loadout(BASE, deck("fire_bolt", "bomb"), deck("spark_bolt")), WandState.START, 100,
                perks);
        check(ids(p).equals(List.of("spark_bolt", "spark_bolt", "fire_bolt", "fire_bolt")) && p.manaSpent() == 12
                && p.emissions().get(0).mods().knockback() == 1.0, "always: perks apply, for the mana of the fire bolt");
    }

    private static final SpellDef TWO_SHOTS = SpellDef.bolt("two_shots", "Two Shots", 5, Spells.SPARK_BOLT.bolt())
            .uses(2);

    private static Loadout withUses(List<SpellDef> row, Integer... uses) {
        return new Loadout(BASE, row, List.of(), List.of(uses));
    }

    private static ShotResult fire(Loadout staff, WandState from) {
        return Shot.fire(staff, from, 100, ShotRules.NONE);
    }

    private static ShotResult shot(String... ids) {
        return Shot.fire(BASE, deck(ids), WandState.START, 1000);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    /** Big multicasts and formations (Noita: BURST_8, BURST_X and the *_SHAPE spells). */
    private static void formations() {
        check(near(Formation.angle(180, 0, 2), 0) && near(Formation.angle(180, 1, 2), 180),
                "formation: one ahead, one behind");
        check(near(Formation.angle(45, 0, 2), -45) && near(Formation.angle(45, 1, 2), 45), "formation: a fork");
        check(near(Formation.angle(90, 0, 3), -90) && near(Formation.angle(90, 1, 3), 0)
                && near(Formation.angle(90, 2, 3), 90), "formation: ahead and both sides");
        check(near(Formation.angle(180, 1, 6), 60) && near(Formation.angle(180, 5, 6), 300), "formation: a ring of six");
        check(Formation.angle(45, 0, 1) == 0 && Formation.angle(0, 1, 3) == 0, "formation: one spell flies straight");

        ShotResult eight = shot("octuple_spell", "spark_bolt", "spark_bolt", "spark_bolt", "spark_bolt", "spark_bolt",
                "spark_bolt", "spark_bolt", "spark_bolt", "spark_bolt");
        check(eight.emissions().size() == 8 && !eight.reloaded(), "octuple: 8 of 9 sparks");
        ShotResult all = shot("cast_all", "spark_bolt", "fire_bolt", "spark_bolt");
        check(all.emissions().size() == 3 && all.reloaded(), "cast all: the whole row");
        check(shot("cast_all").emissions().isEmpty(), "cast all: nothing after it, nothing cast");
        // It counts the spells once, so one that draws another takes from the count and the last draw wraps.
        ShotResult mod = shot("spark_bolt", "cast_all", "damage_plus", "fire_bolt");
        check(mod.emissions().size() == 1, "cast all: only its own shot, starting at the spark");
        ShotResult second = Shot.fire(BASE, deck("spark_bolt", "cast_all", "damage_plus", "fire_bolt"), mod.next(), 1000);
        check(second.emissions().size() == 2 && second.emissions().get(1).spell() == Spells.SPARK_BOLT,
                "cast all: the modifier's draw makes the second one wrap to the spark");

        ShotResult fork = shot("formation_fork", "spark_bolt", "fire_bolt", "spark_bolt");
        check(fork.emissions().size() == 2 && fork.emissions().stream().allMatch(e -> e.mods().patternDeg() == 45),
                "formation: both spells know the shape");
        // The outer formation decides (Noita sets the shape after drawing).
        ShotResult nested = shot("formation_back", "formation_trident", "spark_bolt", "spark_bolt", "spark_bolt",
                "spark_bolt");
        check(nested.emissions().size() == 4 && nested.emissions().get(0).mods().patternDeg() == 180,
                "formation: the first of two decides the shape");
        // In a payload it shapes the payload only.
        Emission t = shot("spark_bolt_trigger", "formation_ring", "spark_bolt", "spark_bolt", "spark_bolt", "spark_bolt",
                "spark_bolt", "spark_bolt").emissions().get(0);
        check(t.mods().patternDeg() == 0 && t.payload().size() == 6 && t.payload().get(0).mods().patternDeg() == 180,
                "formation: a ring as payload");
    }

    /** Modifiers that only change numbers. */
    private static void numberModifiers() {
        check(Mods.NONE.addGravity(1).equals(Mods.NONE.addGravity(1)) && !Mods.NONE.addGravity(1).equals(Mods.NONE)
                && Mods.NONE.gravityAdd() == 0, "mods: compared by value, never changed in place");
        Mods m = mods("gravity", "gravity", "anti_gravity", "spark_bolt");
        check(near(m.gravityAdd(), 0.06), "gravity adds up and anti-gravity takes it off");
        check(mods("bounce", "no_bounce", "spark_bolt").bounces() == 0
                && mods("no_bounce", "bounce", "spark_bolt").bounces() == 10
                && mods("no_bounce", "bounce", "spark_bolt").noOwnBounces(), "no bounce: only a bounce after it counts");
        check(mods("no_blast", "explosive_projectile", "spark_bolt").blastScale() == 0, "no blast: whatever the order");
        Mods dense = mods("dense_blast", "bomb");
        check(near(dense.blastScale(), 0.4) && near(dense.blastDamage(), 2.0) && dense.damageMult() == 1.0,
                "dense blast: smaller, stronger, and hits stay as they are");
        check(mods("harmless_shot", "damage_plus", "spark_bolt").harmless(), "hollow shot: more damage doesn't undo it");
        check(mods("bloodthirst", "spark_bolt").hitsCaster() && mods("recoil", "recoil", "spark_bolt").recoil() == 1.4,
                "bloodthirst and kickback");
        check(mods("instant_end", "long_life", "spark_bolt").lifetimeAdd() == -37
                && mods("long_life", "short_life", "spark_bolt").lifetimeAdd() == 16, "lifetime modifiers");
        BoltParams spark = Spells.SPARK_BOLT.bolt();
        int all = spark.lifetimeTicks();
        check(Lifetime.of(spark, Mods.NONE, 2) == all && Lifetime.of(spark, Mods.NONE.addLifetime(-all - 1), 0) == -1
                && Lifetime.of(spark, Mods.NONE.addLifetime(-all - 1), 1) == 1
                && Lifetime.of(spark, Mods.NONE.addLifetime(-all - 2), 0) == 1
                && Lifetime.of(spark, Mods.NONE.addLifetime(-all - 2), 3) == -1, "lifetime: only exactly -1 is endless");
        BoltParams nowhere = Spells.NOWHERE.bolt();
        check(Lifetime.of(nowhere, Mods.NONE, 2) == 7 && Lifetime.of(nowhere, Mods.NONE.addLifetime(-14), 0) == -1
                && Lifetime.of(nowhere, Mods.NONE.addLifetime(30), 0) == 37, "nowhere: below 1 there is no way back");
        check(shot("quick_recharge", "spark_bolt").waitTicks() == 30 - 8, "quick recharge: 8 ticks off");
        check(shot("quick_recharge", "spark_bolt", "spark_bolt").waitTicks() == 10 - 3, "quick recharge: cast delay too");
    }

    private static ShotResult shot(Situation around, WandState from, String... ids) {
        return Shot.fire(new Loadout(BASE, deck(ids)), from, 1000, ShotRules.NONE, around);
    }

    private static List<String> fired(ShotResult r) {
        return r.emissions().stream().map(e -> e.spell().id()).toList();
    }

    /** "If" spells (Noita: IF_ENEMY and so on). */
    private static void requirements() {
        Situation foes = new Situation(true, false, false, List.of(), 100, 0, 0);
        String[] full = {"if_foes", "fire_bolt", "if_else", "spark_bolt", "if_end", "arcane_orb"};
        ShotResult met = shot(foes, WandState.START, full);
        check(fired(met).equals(List.of("fire_bolt")) && met.next().pos() == 5, "if: met, the else part is skipped");
        ShotResult not = shot(Situation.NONE, WandState.START, full);
        check(fired(not).equals(List.of("spark_bolt")) && not.next().pos() == 4, "if: not met, the else part is cast");
        check(fired(shot(Situation.NONE, not.next(), full)).equals(List.of("arcane_orb")), "if: end just draws on");
        String[] plain = {"if_foes", "fire_bolt", "spark_bolt", "arcane_orb"};
        check(fired(shot(Situation.NONE, WandState.START, plain)).equals(List.of("spark_bolt")),
                "if: without an end only the next spell is skipped");
        check(fired(shot(foes, WandState.START, plain)).equals(List.of("fire_bolt")), "if: met without an end");
        check(fired(shot(Situation.NONE, WandState.START, "if_foes", "fire_bolt", "spark_bolt", "if_end", "arcane_orb"))
                .equals(List.of("arcane_orb")), "if: skips up to the end");
        check(fired(shot(Situation.NONE, WandState.START, "if_foes", "fire_bolt", "if_foes", "spark_bolt", "arcane_orb",
                "if_end")).equals(List.of("fire_bolt")),
                "if: an end after another if isn't its own; the second skips the rest, so its draw wraps to the first");
        // What a met requirement skips stays skipped while spells before it wait for later shots.
        String[] two = {"if_foes", "fire_bolt", "magic_arrow", "if_else", "spark_bolt", "if_end", "arcane_orb"};
        ShotResult one = shot(foes, WandState.START, two);
        check(one.next().pos() == 2 && one.next().skipped().equals(List.of(3, 4, 5)), "if: remembers what it skipped");
        ShotResult second = shot(Situation.NONE, one.next(), two);
        check(fired(second).equals(List.of("magic_arrow")) && second.next().pos() == 6, "if: next shot, before the else");
        check(fired(shot(Situation.NONE, second.next(), two)).equals(List.of("arcane_orb")), "if: then what follows");
        // Every other time, kept across shots and recharges.
        ShotResult a = shot(Situation.NONE, WandState.START, "if_other_time", "fire_bolt", "spark_bolt");
        ShotResult b = shot(Situation.NONE, new WandState(0, 0, 0, a.next().alternate(), List.of()), "if_other_time",
                "fire_bolt", "spark_bolt");
        check(fired(a).equals(List.of("fire_bolt")) && fired(b).equals(List.of("spark_bolt"))
                && a.next().alternate() && !b.next().alternate(), "if: every other time");
        check(fired(shot(new Situation(false, true, false, List.of(), 100, 0, 0), WandState.START, "if_projectiles", "fire_bolt",
                "spark_bolt")).equals(List.of("fire_bolt")) && fired(shot(new Situation(false, false, true, List.of(), 100, 0, 0),
                WandState.START, "if_wounded", "fire_bolt", "spark_bolt")).equals(List.of("fire_bolt")),
                "if: projectiles and wounds");
        check(fired(shot("add_trigger", "if_foes", "spark_bolt", "fire_bolt")).equals(List.of("spark_bolt")),
                "if: an added trigger passes over it");
    }

    /** Spells that cast copies of others (Noita: the Greek letters and DUPLICATE). */
    private static void copies() {
        ShotResult next = shot("copy_next_two", "fire_bolt", "spark_bolt");
        check(fired(next).equals(List.of("fire_bolt", "spark_bolt")) && next.next().pos() == 1
                && near(next.manaSpent(), 80), "copy: the next two for the price of the copier, and they stay");
        check(next.waitTicks() == 10 + 12 + 3, "copy: a copy's cast delay counts, got " + next.waitTicks());
        ShotResult draws = shot("copy_next_two", "damage_plus", "fire_bolt");
        check(fired(draws).equals(List.of("fire_bolt", "fire_bolt")) && draws.emissions().get(0).mods().damageAdd() == 6,
                "copy: a copied modifier draws, here itself and then the bolt: " + fired(draws));
        WandState after = shot("fire_bolt", "copy_first", "spark_bolt").next();
        check(fired(shot(Situation.NONE, after, "fire_bolt", "copy_first", "spark_bolt")).equals(List.of("fire_bolt")),
                "copy: the first spell of the row again");
        check(fired(shot("copy_last", "fire_bolt", "spark_bolt")).equals(List.of("spark_bolt")), "copy: the last one");
        ShotResult self = shot("copy_first");
        check(self.emissions().isEmpty() && self.waitTicks() == 30, "copy: copying itself ends after a few levels");
        ShotResult all = shot("copy_all", "damage_plus", "fire_bolt", "spark_bolt_trigger");
        check(fired(all).equals(List.of("fire_bolt", "spark_bolt_trigger")) && all.next().pos() == 1
                && all.emissions().get(0).mods().damageAdd() == 3 && all.emissions().get(1).payload().isEmpty(),
                "copy: all of them, without draws, so a trigger is empty");
        ShotResult mods = shot("copy_modifiers", "fire_bolt", "damage_plus", "speed_up", "add_trigger");
        check(fired(mods).equals(List.of("fire_bolt")) && mods.emissions().get(0).mods().damageAdd() == 3
                && mods.emissions().get(0).mods().speedMult() == 2 && mods.waitTicks() == 10 + 17 + 3,
                "copy: all modifiers, their delays left out, then the next spell");
        ShotResult force = shot("copy_projectiles", "fire_bolt", "damage_plus", "spark_bolt");
        check(fired(force).equals(List.of("fire_bolt", "spark_bolt")) && force.next().pos() == 1
                && force.emissions().get(0).mods().damageAdd() == 0, "copy: projectiles only");
        ShotResult encore = shot("double_spell", "fire_bolt", "copy_shot", "spark_bolt", "arcane_orb", "arcane_orb");
        check(fired(encore).equals(List.of("fire_bolt", "spark_bolt", "arcane_orb", "fire_bolt", "arcane_orb")),
                "encore: the copied double draws two, then the fire bolt again, then its own draw: " + fired(encore));
        String place = Spells.all().stream().filter(d -> d.kind() == SpellKind.AREA && d.draw() == 0).findFirst().get().id();
        ShotResult places = shot("copy_standing", "fire_bolt", place);
        check(fired(places).equals(List.of(place, "fire_bolt")) && places.usesSpent().isEmpty()
                && places.waitTicks() == 10 + 10 + 3, "copy: standing spells only, then the next spell");
        List<SpellDef> other = deck("arcane_orb");
        check(fired(shot(new Situation(false, false, false, other, 100, 0, 5), WandState.START, "copy_borrowed", "spark_bolt"))
                .equals(List.of("arcane_orb", "spark_bolt"))
                && fired(shot(new Situation(false, false, false, other, 100, 0, 0), WandState.START, "copy_borrowed",
                "spark_bolt")).equals(List.of("spark_bolt")), "borrowed: from another staff, unknown in the preview");
        // Copies don't use up the spell they copy.
        check(shot("copy_last", "spark_bolt", "bomb").usesSpent().isEmpty(), "copy: takes no use of the bomb");
        String[] many = new String[26];
        java.util.Arrays.fill(many, "copy_all");
        many[25] = "octuple_spell";
        check(shot(many).emissions().size() <= Shot.MAX_ACTS, "copy: 25 grand echoes still end");
    }

    /** Splits (Noita: DIVIDE_2 and so on). */
    private static void splits() {
        ShotResult three = shot("split_3", "fire_bolt", "spark_bolt");
        check(fired(three).equals(List.of("fire_bolt", "fire_bolt", "fire_bolt")) && three.next().pos() == 2
                && near(three.manaSpent(), 50), "split: three for the price of the split, and the spell is used up");
        Mods m = three.emissions().get(0).mods();
        check(m.damageAdd() == -3 && m.patternDeg() == 5 && three.waitTicks() == 10 + 12,
                "split: weaker, a narrow fan, only its own delay");
        ShotResult six = shot("split_2", "split_3", "fire_bolt", "spark_bolt");
        check(six.emissions().size() == 6 && six.next().pos() == 3, "split: twice three, all three spells used up, got "
                + six.emissions().size() + " and " + six.next());
        check(shot("split_4", "bomb", "spark_bolt").usesSpent().equals(List.of(1)), "split: four bombs for one use");
        check(shot("split_4", "split_4", "split_4", "split_4", "split_4", "fire_bolt").emissions().size() == 64,
                "split: from the fourth on only once");
        ShotResult inner = shot("split_4", "split_4", "split_10", "fire_bolt");
        check(inner.emissions().size() == 16 && inner.usesSpent().equals(List.of(2, 2, 2, 2)),
                "split: one inside others loses a use each time it is cast anew: " + inner.usesSpent());
        check(mods("explosive_projectile", "split_2", "bomb").explosionAdd() == 1.2
                && mods("split_4", "bomb").explosionAdd() == 0, "split: shrinks added blasts only");
        check(shot("split_2").emissions().isEmpty(), "split: nothing to split");
    }

    /** The refresh (Noita: RESET). */
    private static void refresh() {
        String[] ids = {"spark_bolt", "refresh", "fire_bolt"};
        ShotResult first = shot(ids);
        ShotResult back = shot(Situation.NONE, first.next(), ids);
        check(back.emissions().isEmpty() && !back.reloaded() && back.next().pos() == 0 && back.waitTicks() == 10
                && back.next().rechargeAcc() == -8, "refresh: back to the start without a recharge");
        // Within a multicast the draws go on from the refreshed row, and it can't wrap any more.
        ShotResult twice = shot("spark_bolt_trigger", "bomb", "refresh");
        check(twice.usesSpent().equals(List.of(1)), "refresh: not reached, the bomb is used");
        ShotResult kept = shot("double_spell", "bomb", "refresh", "spark_bolt");
        check(fired(kept).equals(List.of("bomb")) && kept.usesSpent().isEmpty() && kept.next().pos() == 0,
                "refresh: a bomb before it in the same shot keeps its use");
        ShotResult free = shot("triple_spell", "bomb", "refresh", "spark_bolt");
        check(fired(free).equals(List.of("bomb", "bomb")) && free.usesSpent().isEmpty() && free.reloaded(),
                "refresh: the third draw is the triple spell again, so another bomb; none is used up: " + fired(free)
                        + free.usesSpent());
        // On a shuffle staff the saved position belongs to the new order.
        StaffStats mixed = BASE.withShuffle(true);
        Loadout staff = new Loadout(mixed, deck("refresh", "spark_bolt", "fire_bolt", "arcane_orb"));
        WandState at = new WandState(0, 0, 7);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 40; i++) {
            ShotResult r = Shot.fire(staff, at, 1000, ShotRules.NONE, Situation.NONE);
            seen.addAll(fired(r));
            at = r.next();
        }
        check(seen.size() == 3, "refresh: a shuffle staff goes on through new orders, saw " + seen);
    }

    private static Situation luck(long seed, double health) {
        return new Situation(false, false, false, List.of(), health, 0, seed);
    }

    /** Random spells (Noita: RANDOM_SPELL, DRAW_RANDOM and so on). */
    private static void randomSpells() {
        java.util.Set<String> any = new java.util.HashSet<>();
        java.util.Set<String> own = new java.util.HashSet<>();
        boolean modified = false;
        boolean same = true;
        int mostActs = 0;
        for (int seed = 1; seed <= 3000; seed++) {
            any.addAll(fired(shot(luck(seed, 100), WandState.START, "random_projectile")));
        }
        for (int seed = 1; seed <= 400; seed++) {
            own.addAll(fired(shot(luck(seed, 100), WandState.START, "copy_random", "spark_bolt", "fire_bolt")));
            same &= shot(luck(seed, 100), WandState.START, "random_standing").emissions().getFirst().spell().kind()
                    == SpellKind.AREA;
            ShotResult m = shot(luck(seed, 100), WandState.START, "random_modifier", "spark_bolt");
            modified |= !m.emissions().isEmpty() && !m.emissions().get(0).mods().equals(Mods.NONE);
            List<String> thrice = fired(shot(luck(seed, 100), WandState.START, "copy_random_thrice", "spark_bolt",
                    "fire_bolt"));
            same &= thrice.size() == 3 && java.util.Set.copyOf(thrice).size() == 1;
            mostActs = Math.max(mostActs, shot(luck(seed, 100), WandState.START, "random_spell", "random_spell",
                    "copy_three_random", "spark_bolt").emissions().size());
        }
        long projectiles = Spells.all().stream().filter(d -> d.kind() == SpellKind.PROJECTILE).count();
        check(any.size() == projectiles, "random: every projectile comes up, " + any.size() + " of " + projectiles);
        check(own.equals(java.util.Set.of("spark_bolt", "fire_bolt")), "random: from the row " + own);
        check(modified && same && mostActs <= Shot.MAX_ACTS, "random: a modifier; a standing spell; one spell three times");
        check(fired(shot(luck(9, 100), WandState.START, "copy_random", "spark_bolt", "fire_bolt")).equals(
                fired(shot(luck(9, 100), WandState.START, "copy_random", "spark_bolt", "fire_bolt"))),
                "random: the same luck, the same shot");
        check(shot("random_spell").emissions().isEmpty() && shot("copy_random", "spark_bolt").emissions().isEmpty(),
                "random: nothing in the preview");
        check(shot(luck(3, 100), WandState.START, "copy_random_thrice", "bomb").usesSpent().equals(List.of(1)),
                "random: three bombs for one use");
    }

    /** The next projectile several times (Noita: I_SHOT and so on). */
    private static void moreOfNext() {
        ShotResult six = shot("sextuplet", "fire_bolt", "spark_bolt");
        check(fired(six).size() == 6 && java.util.Set.copyOf(fired(six)).equals(java.util.Set.of("fire_bolt"))
                && near(six.manaSpent(), 125 + 6 * 12) && six.emissions().get(5).mods().patternDeg() == 180
                && six.waitTicks() == 10 + 3, "more: six, each for its mana, one cast delay");
        ShotResult poor = Shot.fire(BASE, deck("triplet_cross", "arcane_orb"), WandState.START, 55 + 70);
        check(poor.emissions().size() == 2, "more: two extra orbs paid, none left for the spell itself");
        ShotResult trigger = shot("twin_fork", "spark_bolt_trigger", "fire_bolt");
        check(trigger.emissions().size() == 2 && trigger.emissions().get(0).payload().isEmpty()
                && trigger.emissions().get(1).payload().size() == 1, "more: the extra one carries no payload");
        check(shot("twin_back", "damage_plus", "fire_bolt").emissions().size() == 1, "more: only straight before it");
        check(six.usesSpent().equals(List.of(0)), "more: takes one of its uses");
    }

    /** What a projectile does besides flying and hitting. */
    private static void extras() {
        check(mods("bounce_pop", "bounce_zap", "spark_bolt").extras().equals(List.of(Extra.BOUNCE_ZAP))
                && mods("bounce_pop", "bounce_zap", "spark_bolt").bounces() == 2,
                "extras: one effect per bounce, the last one, but both bounces");
        check(mods("throw_fire", "throw_fire", "bounce_pop", "spark_bolt").extras().equals(List.of(Extra.THROW_FIRE,
                Extra.THROW_FIRE, Extra.BOUNCE_POP)), "extras: the others add up");
        check(!Mods.NONE.addExtra(Extra.CHAIN).equals(Mods.NONE) && Mods.NONE.extras().isEmpty(), "extras: part of the values");
        check(mods("through_blocks", "spark_bolt").throughBlocks() && mods("chill", "chill", "spark_bolt").chill() == 120
                && mods("chain", "spark_bolt").lifetimeAdd() == -10, "extras: through blocks, chill, chain");
        check(mods("crit_wet", "crit_burning", "ignite", "spark_bolt").critOn().equals(java.util.Set.of(Condition.WET,
                Condition.BURNING)) && mods("ignite", "spark_bolt").ignite() == 4, "extras: criticals by condition, fire");
        check(mods("curse_wasting", "curse_wasting", "curse_bolts", "from_caster", "spark_bolt").curses().equals(
                List.of(Curse.WASTING, Curse.WASTING, Curse.BOLTS))
                && mods("from_caster", "spark_bolt").fromCaster() && !mods("spark_bolt").fromCaster(),
                "extras: curses add up; cast from the caster");
        check(mods("tint_red", "tint_none", "charge", "charge", "spark_bolt").tint() == Tint.INVISIBLE
                && mods("charge", "charge", "spark_bolt").charge() == 2, "extras: the last colour stays; charges add up");
        check(mods("wider_beams", "wider_beams", "spark_bolt").beams() == 2, "extras: beams get wider each time");
        check(mods("bounce_zap", "bounce_ray", "bounce_beams", "spark_bolt").extras().equals(
                List.of(Extra.BOUNCE_BEAMS)), "extras: one thing at a bounce, the last one");
        ShotResult torch = shot("torch", "ward", "spark_bolt");
        check(fired(torch).equals(List.of("spark_bolt")) && torch.manaSpent() == Spells.SPARK_BOLT.manaCost(),
                "passive: it passes the turn on, for free");
        check(fired(shot("add_trigger", "torch", "spark_bolt", "fire_bolt")).equals(List.of("spark_bolt")),
                "passive: a trigger looks past it");
        for (Passive passive : Passive.values()) {
            check(passive.spell() != null && passive.spell().kind() == SpellKind.PASSIVE
                    && Passive.on(new Loadout(BASE, deck("spark_bolt"), List.of(passive.spell()))).contains(passive),
                    "passive: a spell for " + passive + ", also when always cast");
        }
        check(Passive.wispDamage(100, 100) == 2 && Passive.wispDamage(74, 100) == 4 && Passive.wispDamage(0, 100) == 10,
                "passive: a wisp hits harder the more its holder is hurt");
        java.util.Random chance = new java.util.Random(4);
        boolean found = false;
        for (int i = 0; i < 5000; i++) {
            found |= SpellDepth.pick(chance::nextDouble, 3, d -> !d.limited() || d.kind() == SpellKind.OTHER) == Spells.LAST_PAGE;
        }
        check(!found && SpellDepth.pick(chance::nextDouble, 3, d -> d == Spells.LAST_PAGE) == null,
                "the last page never turns up by chance");
        check(mods("recoil", "no_recoil", "spark_bolt").recoil() == 0 && mods("recoil", "spark_bolt").recoil() > 0,
                "recoil: none left, and never the other way");
        check(mods("charm_blighted", "raise_dead", "spark_bolt").extras().containsAll(List.of(Extra.CHARM, Extra.RAISE)),
                "both ways to win enemies over");
        ShotResult gone = shot("nowhere");
        check(gone.waitTicks() >= 200, "nowhere: a long wait after it, " + gone.waitTicks());
        ShotResult steady = shot("quick_recharge", "steady", "spark_bolt");
        check(steady.waitTicks() == 30 && steady.reloaded() && fired(steady).equals(List.of("spark_bolt")),
                "steady: 30 ticks, whatever came before, " + steady.waitTicks());
        for (Extra extra : Extra.values()) {
            check(Spells.all().stream().filter(d -> d.modifier() != null
                    && d.modifier().apply(Mods.NONE).extras().contains(extra)).count() == 1, "extras: a spell for " + extra);
        }
    }

    /** Power for mana or health. */
    private static void prices() {
        ShotResult pour = Shot.fire(BASE, deck("mana_to_damage", "spark_bolt"), WandState.START, 100);
        check(near(pour.emissions().get(0).mods().damageAdd(), 9) && near(pour.manaLeft(), 35),
                "price: 60 mana for 9 damage, 40 stay for the spark");
        check(Shot.fire(BASE, deck("mana_to_damage", "spark_bolt"), WandState.START, 30).emissions().get(0).mods()
                .damageAdd() == 0, "price: too little mana, no damage, still a shot");
        ShotResult blood = shot(luck(0, 100), WandState.START, "health_to_damage", "spark_bolt");
        check(near(blood.healthSpent(), 20) && near(blood.emissions().get(0).mods().damageAdd(), 13), "price: health");
        check(shot(luck(0, 5), WandState.START, "health_to_damage", "spark_bolt").healthSpent() == 0,
                "price: not from the nearly dead");
        ShotResult drip = shot(luck(0, 100), WandState.START, "health_to_mana", "spark_bolt");
        check(near(drip.healthSpent(), 4) && near(drip.manaSpent(), 5 - 90), "price: 90 mana for 4 health");
        check(near(shot(luck(0, 2), WandState.START, "health_to_mana", "spark_bolt").healthSpent(), 1)
                && shot(luck(0, 0.5), WandState.START, "health_to_mana", "spark_bolt").healthSpent() == 0,
                "price: never the last point");
        ShotResult gold = shot(new Situation(false, false, false, List.of(), 100, 4000, 0), WandState.START,
                "gold_to_damage", "spark_bolt");
        check(gold.goldSpent() == 200 && near(gold.emissions().get(0).mods().damageAdd(), 12 + 9), "price: 5% of the gold");
        check(shot(new Situation(false, false, false, List.of(), 100, 50, 0), WandState.START, "gold_to_damage",
                "spark_bolt").goldSpent() == 10 && shot("gold_to_damage", "spark_bolt").goldSpent() == 0,
                "price: at least 10 gold, or none at all");
        double low = 0;
        double high = 0;
        for (int seed = 1; seed <= 400; seed++) {
            double d = shot(luck(seed, 100), WandState.START, "random_damage", "spark_bolt").emissions().get(0).mods()
                    .damageAdd();
            low = Math.min(low, d);
            high = Math.max(high, d);
        }
        check(low == -15 && high == 20, "price: the gamble goes from " + low + " to " + high);
        check(near(shot("add_trigger", "mana_to_damage", "spark_bolt", "fire_bolt").emissions().get(0).mods().damageAdd(),
                0.15 * (1000 - 10 - 40)), "price: works behind an added trigger as well");
    }

    /** Paths, homing kinds and the expiry trigger. */
    private static void paths() {
        check(mods("spark_bolt").paths().isEmpty(), "path: none by default");
        Mods m = mods("path_hover", "path_weave", "path_weave", "spark_bolt");
        check(m.paths().equals(java.util.Set.of(Path.WEAVE, Path.HOVER)) && near(m.speedMult(), 4.0),
                "path: twice the same path is one, but its speed counts twice");
        check(List.copyOf(m.paths()).equals(List.of(Path.WEAVE, Path.HOVER)), "path: always in the same order");
        for (Path path : Path.values()) {
            check(Spells.all().stream().anyMatch(d -> d.kind() == SpellKind.MODIFIER && d.modifier() != null
                    && d.modifier().apply(Mods.NONE).paths().contains(path)), "path: a spell gives " + path);
        }
        check(mods("homing_caster", "spark_bolt").returning() > 0, "homecoming pulls back");
        Emission e = shot("add_expire_trigger", "path_ping_pong", "spark_bolt", "fire_bolt").emissions().get(0);
        check(e.trigger() == TriggerKind.EXPIRE && e.payload().size() == 1
                && e.mods().paths().contains(Path.PING_PONG), "expiry trigger: like the other two, modifiers included");
        check(shot("add_trigger", "add_expire_trigger", "spark_bolt", "fire_bolt").emissions().get(0).trigger()
                == TriggerKind.HIT, "expiry trigger: skipped by another one, as they all are");
    }

    private static Mods mods(String... ids) {
        return shot(ids).emissions().get(0).mods();
    }

    /** Spells with limited uses (Noita: uses_remaining in draw_action and move_hand_to_discarded). */
    private static void limitedUses() {
        check(Spells.BOMB.maxUses() == 4 && Spells.CAST_ALL.maxUses() == 30 && !Spells.SPARK_BOLT.limited(),
                "uses: bomb 4, empty the staff 30, a spark bolt any number");
        SpellDef changed = Spells.BOMB.desc("x").delays(1, 1).changes(m -> m).resetCastDelay();
        check(changed.maxUses() == 4 && Spells.BOMB.alwaysLimited().delays(1, 1).staysLimited(),
                "uses: changing a spell's other numbers keeps its uses");
        check(new Loadout(BASE, List.of(TWO_SHOTS, Spells.SPARK_BOLT)).uses().equals(List.of(2, -1)),
                "uses: a staff without a count has them all");

        // Each cast costs one use; a shot that doesn't cast it costs none.
        List<SpellDef> row = List.of(TWO_SHOTS, Spells.SPARK_BOLT, Spells.FIRE_BOLT);
        ShotResult s = fire(withUses(row, 2, -1, -1), WandState.START);
        check(s.usesSpent().equals(List.of(0)), "uses: casting it costs one, got " + s.usesSpent());
        check(fire(withUses(row, 1, -1, -1), s.next()).usesSpent().isEmpty(), "uses: the spark after it costs none");

        // A spent spell is as good as an empty slot: passed over, never the reason for a shot without anything.
        Loadout spent = withUses(row, 0, -1, -1);
        check(spent.next(WandState.START) == 1, "uses: a spent spell is not next");
        ShotResult t = fire(spent, WandState.START);
        check(ids(t).equals(List.of("spark_bolt")) && t.next().pos() == 2 && t.fizzles() == 0,
                "uses: a spent spell is passed over");
        ShotResult last = fire(withUses(List.of(Spells.SPARK_BOLT, TWO_SHOTS), -1, 0), WandState.START);
        check(last.reloaded(), "uses: with only spent spells left the staff recharges at once");
        check(!withUses(List.of(TWO_SHOTS), 0).canFire() && withUses(List.of(TWO_SHOTS), 0).hasSpells(),
                "uses: a staff with nothing but spent spells can't fire");
        check(fire(withUses(List.of(TWO_SHOTS), 0), WandState.START).emissions().isEmpty(), "uses: and fires nothing");
        // A wrap doesn't bring it back, and a modifier isn't wasted on it.
        ShotResult wrap = fire(withUses(List.of(TWO_SHOTS, Spells.FIRE_BOLT, Spells.DAMAGE_PLUS), 0, -1, -1),
                new WandState(2, 0));
        check(ids(wrap).equals(List.of("fire_bolt")), "uses: a wrap passes a spent spell over too: " + ids(wrap));
        // The order of a shuffle staff doesn't change when a spell runs out in the middle of a pass.
        Loadout full = new Loadout(BASE.withShuffle(true), row, List.of(), List.of(1, -1, -1));
        Loadout after = new Loadout(BASE.withShuffle(true), row, List.of(), List.of(0, -1, -1));
        boolean ok = true;
        for (long seed = 1; seed <= 60; seed++) {
            List<Integer> cast = new ArrayList<>();
            WandState at = new WandState(0, 0, seed);
            for (int i = 0; i < 3; i++) {
                ShotResult x = fire(cast.contains(0) ? after : full, at);
                cast.addAll(x.castSlots());
                at = x.next();
                ok &= x.reloaded() == (i == 2);
            }
            ok &= cast.stream().sorted().toList().equals(List.of(0, 1, 2));
        }
        check(ok, "uses: running out mid-pass doesn't disturb a shuffled pass");

        // Payload spells and multicasts cost their uses; a shot without a projectile costs none.
        ShotResult pay = fire(withUses(List.of(Spells.SPARK_BOLT_TRIGGER, TWO_SHOTS), -1, 2), WandState.START);
        check(pay.usesSpent().equals(List.of(1)), "uses: a payload costs one");
        SpellDef boost = SpellDef.modifier("boost", "Boost", 0, m -> m.addDamage(1)).uses(3);
        check(fire(withUses(List.of(boost), 3), WandState.START).usesSpent().isEmpty(),
                "uses: a modifier with nothing to change keeps its use");
        check(fire(withUses(List.of(boost, Spells.SPARK_BOLT), 3, -1), WandState.START).usesSpent()
                .equals(List.of(0)), "uses: with a projectile it costs one");
        // Add Trigger spends its projectile's use although it is never drawn; one it can't afford costs nothing.
        ShotResult add = fire(withUses(List.of(Spells.ADD_TRIGGER, TWO_SHOTS, Spells.SPARK_BOLT), -1, 2, -1),
                WandState.START);
        check(add.usesSpent().equals(List.of(1)) && add.emissions().get(0).spell() == TWO_SHOTS,
                "uses: an added trigger spends the projectile's use");
        ShotResult skip = fire(withUses(List.of(Spells.ADD_TRIGGER, TWO_SHOTS, Spells.SPARK_BOLT, Spells.SPARK_BOLT),
                -1, 0, -1, -1), WandState.START);
        check(skip.emissions().get(0).spell() == Spells.SPARK_BOLT, "uses: Add Trigger looks past a spent projectile");
        ShotResult poor = Shot.fire(withUses(List.of(TWO_SHOTS), 2), WandState.START, 1, ShotRules.NONE);
        check(poor.usesSpent().isEmpty() && poor.fizzles() == 1, "uses: a spell skipped for mana keeps its use");
        // The last use can go to an Add Trigger in the same shot that wraps back to the spell: it isn't cast twice.
        ShotResult once = fire(withUses(List.of(Spells.ADD_TRIGGER, TWO_SHOTS, Spells.DOUBLE_SPELL, Spells.SPARK_BOLT),
                -1, 1, -1, -1), WandState.START);
        check(once.usesSpent().equals(List.of(1)) && once.emissions().get(0).payload().size() == 1,
                "uses: the last use is only spent once");

        // Always-cast spells never run out, and a caster can have unlimited uses.
        ShotResult always = Shot.fire(new Loadout(BASE, deck("spark_bolt"), List.of(TWO_SHOTS)), WandState.START, 100,
                ShotRules.NONE);
        check(always.emissions().size() == 2 && always.usesSpent().isEmpty(), "uses: always-cast spells don't run out");
        ShotRules endless = ShotRules.NONE.withUnlimitedUses(true);
        ShotResult free = Shot.fire(withUses(List.of(TWO_SHOTS), 0), WandState.START, 100, endless);
        check(free.emissions().size() == 1 && free.usesSpent().isEmpty(), "uses: unlimited for a caster with that perk");
        ShotResult strict = Shot.fire(withUses(List.of(TWO_SHOTS.alwaysLimited()), 2), WandState.START, 100, endless);
        check(strict.usesSpent().equals(List.of(0)), "uses: except for spells that stay limited");
    }

    /** The staff screen's list. */
    private static void spellSearch() {
        check(Spells.matching(null, "").size() == Spells.all().size(), "list: everything without a filter");
        int byKind = 0;
        for (SpellKind kind : SpellKind.values()) {
            byKind += Spells.matching(kind, " ").size();
        }
        check(byKind == Spells.all().size(), "list: every spell is in one group");
        check(Spells.matching(null, "BOLT spark").contains(Spells.SPARK_BOLT), "list: any case, words in any order");
        check(Spells.matching(SpellKind.MODIFIER, "spark bolt").stream().noneMatch(d -> d == Spells.SPARK_BOLT),
                "list: search stays inside the group");
        check(Spells.matching(null, "no such spell").isEmpty(), "list: nothing found");
    }

    /** Spells that move between a staff and the loose ones its owner carries. */
    private static void rowChanges() {
        RowChange.Spell none = RowChange.Spell.NONE;
        RowChange.Spell spark = RowChange.Spell.fresh(Spells.SPARK_BOLT);
        RowChange.Spell bomb = new RowChange.Spell("bomb", 1);
        RowChange.Spell loose = new RowChange.Spell("bomb", 2);
        List<RowChange.Spell> old = List.of(spark, bomb, none);
        Map<Integer, RowChange.Spell> stock = Map.of(9, loose, 12, spark);
        int nine = RowChange.LOOSE + 9;

        RowChange c = RowChange.of(old, stock, List.of("bomb", "spark_bolt"), List.of(1, 0), 3, false);
        check(c.row().equals(List.of(bomb, spark)) && c.taken().isEmpty() && c.returned().isEmpty(),
                "change: a swap on the staff keeps the uses");
        c = RowChange.of(old, stock, List.of("spark_bolt", "bomb"), List.of(0, nine), 3, false);
        check(c.row().equals(List.of(spark, loose)) && c.taken().equals(Set.of(9)) && c.returned().equals(List.of(bomb)),
                "change: a loose spell takes the place of one, which comes off");
        c = RowChange.of(old, stock, List.of("", "bomb", ""), List.of(-1, 1, -1), 3, false);
        check(c.row().equals(List.of(none, bomb)) && c.returned().equals(List.of(spark)), "change: a slot emptied");
        c = RowChange.of(old, stock, List.of(), List.of(), 3, false);
        check(c.row().isEmpty() && c.returned().equals(List.of(spark, bomb)), "change: everything off");

        check(RowChange.of(old, stock, List.of("spark_bolt", "bomb", "bomb"), List.of(0, 1, 1), 3, false) == null,
                "change: no spell is in two places");
        check(RowChange.of(old, stock, List.of("bomb", "bomb"), List.of(nine, nine), 3, false) == null,
                "change: nor a loose one");
        check(RowChange.of(old, stock, List.of("fire_bolt"), List.of(-1), 3, false) == null, "change: none out of nowhere");
        check(RowChange.of(old, stock, List.of("fire_bolt"), List.of(0), 3, false) == null, "change: none turned into another");
        check(RowChange.of(old, stock, List.of("bomb"), List.of(RowChange.LOOSE + 10), 3, false) == null,
                "change: none from an empty place");
        c = RowChange.of(old, stock, List.of("spark_bolt", "bomb", "", "bomb"), List.of(0, 1, -1, nine), 3, false);
        check(c.row().size() == 2 && c.taken().isEmpty(), "change: what is past the last slot stays loose");

        c = RowChange.of(old, stock, List.of("fire_bolt", "bomb", "bomb"), List.of(-1, 1, 1), 3, true);
        check(c.row().equals(List.of(RowChange.Spell.fresh(Spells.get("fire_bolt")), bomb, RowChange.Spell.fresh(Spells.get("bomb"))))
                && c.returned().isEmpty(), "change: free spells are new ones, and those that come off are gone");
        c = RowChange.of(old, stock, List.of("bomb"), List.of(nine), 3, true);
        check(c.taken().isEmpty() && c.row().getFirst().uses() == Spells.get("bomb").maxUses(),
                "change: free spells leave the loose ones alone");
    }

    /** Staffs found in the world (Noita: generate_gun). */
    private static void foundStaffs() {
        int n = 4000, levels = StaffGenerator.MAX_LEVEL;
        double[] mana = new double[levels], charge = new double[levels], slots = new double[levels];
        double[] shuffled = new double[levels];
        int rare = 0, slow = 0, fast = 0, multi = 0, always = 0, silent = 0;
        boolean fits = true, fires = true, ordered = true, affordable = true, alwaysFine = true;
        java.util.Set<StaffTier> looks = new java.util.HashSet<>();
        java.util.Set<String> spells = new java.util.HashSet<>();
        for (int level = 1; level <= levels; level++) {
            for (long seed = 0; seed < n; seed++) {
                FoundStaff f = StaffGenerator.roll(seed, level, false);
                StaffStats st = f.stats();
                mana[level - 1] += st.manaMax() / n;
                charge[level - 1] += st.manaChargePerSec() / n;
                slots[level - 1] += (double) st.capacity() / n;
                shuffled[level - 1] += st.shuffle() ? 1.0 / n : 0;
                rare += f.rare() ? 1 : 0;
                double seconds = st.manaMax() / st.manaChargePerSec();
                slow += seconds > 20 ? 1 : 0;
                fast += seconds < 1.5 ? 1 : 0;
                multi += st.spellsPerCast() > 1 ? 1 : 0;
                always += f.alwaysCast().isEmpty() ? 0 : 1;
                looks.add(f.look());
                spells.addAll(f.row());
                List<SpellDef> row = Spells.deck(f.row());
                fits &= row.size() == f.row().size() && !row.isEmpty() && row.size() <= st.capacity()
                        && st.capacity() >= 2 && st.spellsPerCast() <= st.capacity()
                        && st.castDelayTicks() >= 0 && st.rechargeTicks() >= 0;
                fires &= row.getLast().kind() == SpellKind.PROJECTILE;
                affordable &= row.getLast().manaCost() <= st.manaMax();
                alwaysFine &= f.alwaysCast().size() == (f.rare() || !f.alwaysCast().isEmpty() ? 1 : 0)
                        && Spells.deck(f.alwaysCast()).stream().noneMatch(SpellDef::limited);
                Loadout staff = new Loadout(st, row, Spells.deck(f.alwaysCast()));
                silent += Shot.fire(staff, new WandState(0, 0, seed + 1), st.manaMax(), ShotRules.NONE)
                        .emissions().isEmpty() ? 1 : 0;
                ordered &= !StaffGenerator.roll(seed, level, true).stats().shuffle();
            }
        }
        int all = n * levels;
        System.out.printf("found staffs by level: slots %s, mana %s, shuffled %s%n", rounded(slots), rounded(mana),
                rounded(shuffled));
        check(fits, "found: spells are known and fit, and the numbers make sense");
        check(fires && affordable, "found: the last spell is a projectile the staff has the mana for");
        // A dear modifier can leave no mana for the projectile. Noita's generator doesn't look at that either, and the
        // more dear modifiers there are, the more often it happens: about 1 in 100 staffs with the list of 2026-12-29.
        check(silent < all / 50, "found: the first shot fires something, but for " + silent + " of " + all);
        check(ordered, "found: none shuffle where only ones in order are wanted");
        check(alwaysFine, "found: rare ones always cast a spell, none a limited one");
        boolean better = true;
        for (int i = 1; i < levels; i++) {
            better &= mana[i] > mana[i - 1] && charge[i] > charge[i - 1] && slots[i] > slots[i - 1];
        }
        check(better, "found: deeper staffs have more slots and mana");
        check(shuffled[0] > shuffled[levels - 1] && shuffled[0] > 0.5 && shuffled[levels - 1] > 0.2,
                "found: most shuffle at the top, fewer further down");
        check(between(rare, 0.04 * all, 0.06 * all) && between(always, 0.07 * all, 0.11 * all),
                "found: about one in twenty is rare, got " + rare + ", always-cast " + always);
        check(between(slow, 0.1 * all, 0.3 * all) && between(fast, 0.08 * all, 0.25 * all),
                "found: some charge slowly and some fast: " + slow + ", " + fast);
        check(between(multi, 0.1 * all, 0.5 * all), "found: some fire several spells at once: " + multi);
        check(looks.size() == StaffTier.values().length, "found: every staff model turns up: " + looks);
        // As in Noita, staffs are only filled with these three kinds; the others are for sale or lie about.
        long kinds = Spells.all().stream().filter(d -> d.kind() == SpellKind.PROJECTILE || d.kind() == SpellKind.MODIFIER
                || d.kind() == SpellKind.MULTICAST).count();
        check(spells.size() > kinds * 0.9 && spells.size() <= kinds,
                "found: nearly every projectile, modifier and multicast turns up: " + spells.size() + " of " + kinds);

        // Points are traded: of two halves of one level, the quicker staffs have fewer slots.
        List<StaffStats> same = new ArrayList<>();
        for (long seed = 0; seed < n; seed++) {
            FoundStaff f = StaffGenerator.roll(seed, 3, true);
            if (!f.rare()) {
                same.add(f.stats());
            }
        }
        same.sort(java.util.Comparator.comparingInt(StaffStats::rechargeTicks));
        double quick = same.subList(0, same.size() / 2).stream().mapToInt(StaffStats::capacity).average().orElse(0);
        double slower = same.subList(same.size() / 2, same.size()).stream().mapToInt(StaffStats::capacity).average()
                .orElse(0);
        check(quick < slower - 0.5, "found: a quick recharge costs slots: " + quick + " against " + slower);

        check(StaffGenerator.roll(7, 3, false).equals(StaffGenerator.roll(7, 3, false)), "found: same seed, same staff");
        check(!StaffGenerator.roll(7, 3, false).equals(StaffGenerator.roll(8, 3, false)), "found: another seed, another");
        check(StaffGenerator.roll(7, 99, false).equals(StaffGenerator.roll(7, levels, false))
                && StaffGenerator.roll(7, -1, false).equals(StaffGenerator.roll(7, 1, false)),
                "found: levels outside the range use the nearest one");
        check(StaffGenerator.look(StaffTier.MASTER.stats()) == StaffTier.MASTER, "found: a tier's stats look like it");
        // Spells by depth: a dear one is rare at the top.
        java.util.Random rnd = new java.util.Random(5);
        int[] dear = new int[2];
        for (int i = 0; i < 20000; i++) {
            dear[0] += SpellDepth.level(SpellDepth.pick(rnd::nextDouble, 1, d -> true)) == 3 ? 1 : 0;
            dear[1] += SpellDepth.level(SpellDepth.pick(rnd::nextDouble, 3, d -> true)) == 3 ? 1 : 0;
        }
        // By odds, not by share: how many of all spells are strong changes with every spell added.
        double top = dear[0] / (20000.0 - dear[0]);
        double deep = dear[1] / (20000.0 - dear[1]);
        check(dear[0] > 0 && top * 4 < deep, "found: strong spells are rare at the top: " + dear[0] + ", " + dear[1]);
        check(SpellDepth.pick(rnd::nextDouble, 1, d -> false) == null, "found: no spell of a sort that doesn't exist");
    }

    private static boolean between(double x, double low, double high) {
        return x >= low && x <= high;
    }

    private static String rounded(double[] values) {
        return java.util.Arrays.stream(values).mapToObj(v -> String.format(java.util.Locale.ROOT, "%.1f", v))
                .collect(java.util.stream.Collectors.joining(" "));
    }

    /** How strong a colour is: its largest channel minus its smallest. */
    private static int spread(int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    private record Step(int tick, ShotResult result) {
    }

    /** What happened while someone held the fire button until the row ran out (or maxTicks passed). */
    private static final class Run {
        final List<Step> shots = new ArrayList<>();
        int readyAgainAt = -1;
        double totalSpent;
        double manaLeft;
        WandState finalState = WandState.START;

        List<Integer> ticks() {
            return shots.stream().map(Step::tick).toList();
        }

        List<Integer> sizes() {
            return shots.stream().map(s -> s.result().emissions().size()).toList();
        }
    }

    /**
     * Holds the button: fires whenever the wait is over (at most once per tick), regenerating mana
     * every tick, and stops after the shot that reloads the staff. {@code readyAgainAt} is the tick
     * the staff could fire again.
     */
    private static Run hold(StaffStats stats, List<SpellDef> deck, double startMana, int maxTicks) {
        Run r = new Run();
        WandState state = WandState.START;
        double mana = Math.min(startMana, stats.manaMax());
        int nextReady = 0;
        for (int t = 0; t < maxTicks; t++) {
            if (t > 0) {
                mana = Math.min(stats.manaMax(), mana + stats.manaChargePerTick());
            }
            if (t < nextReady) {
                continue;
            }
            ShotResult res = Shot.fire(stats, deck, state, mana);
            r.shots.add(new Step(t, res));
            r.totalSpent += res.manaSpent();
            mana = res.manaLeft();
            state = res.next();
            nextReady = t + Math.max(1, res.waitTicks());
            if (res.reloaded() || deck.isEmpty()) {
                r.readyAgainAt = nextReady;
                break;
            }
        }
        r.manaLeft = mana;
        r.finalState = state;
        return r;
    }

    private static List<SpellDef> deck(String... ids) {
        return Spells.deck(List.of(ids));
    }

    private static final StaffStats BASE = new StaffStats(8, 100, 0, 10, 30, 0);

    public static void main(String[] args) {
        crystalColours();
        // (a) Timing: three sparks, delay 10, recharge 30. Holding fires one per delay, then reloads.
        {
            Run r = hold(BASE, deck("spark_bolt", "spark_bolt", "spark_bolt"), 100, 500);
            check(r.ticks().equals(List.of(0, 10, 20)), "a: shots at ticks 0,10,20 but got " + r.ticks());
            check(r.readyAgainAt == 50, "a: ready again at 50 (last shot + max(delay, recharge)) but got " + r.readyAgainAt);
            check(Math.abs(r.totalSpent - 15) < 1e-9, "a: spends 15 mana but spent " + r.totalSpent);
            check(r.sizes().equals(List.of(1, 1, 1)), "a: one spell per shot: " + r.sizes());
        }
        // (b) Multicast draws two spells in one shot, the leftover goes on the next shot.
        {
            Run r = hold(BASE, deck("double_spell", "spark_bolt", "spark_bolt", "spark_bolt"), 100, 500);
            check(r.sizes().equals(List.of(2, 1)), "b: emissions per shot 2,1 but got " + r.sizes());
            check(r.ticks().equals(List.of(0, 12)), "b: second shot after delay 10+2 but got " + r.ticks());
            check(Math.abs(r.totalSpent - 17) < 1e-9, "b: spends 17 mana but spent " + r.totalSpent);
            check(r.readyAgainAt == 42, "b: ready again at 42 but got " + r.readyAgainAt);
        }
        // (c) A modifier applies to the next spell and adds its delay, all inside one shot.
        {
            Run r = hold(BASE, deck("damage_plus", "spark_bolt"), 100, 500);
            check(r.sizes().equals(List.of(1)), "c: one shot, one emission");
            Emission e = r.shots.get(0).result().emissions().get(0);
            check(e.spell().id().equals("spark_bolt") && e.mods().damageAdd() == 3.0, "c: spark gets +3 damage");
            check(r.readyAgainAt == 30, "c: ready again at 30 but got " + r.readyAgainAt);
        }
        // (d) Modifier before a multicast applies to every spell it draws.
        {
            Run r = hold(BASE, deck("speed_up", "double_spell", "spark_bolt", "spark_bolt"), 100, 500);
            List<Emission> es = r.shots.get(0).result().emissions();
            check(r.shots.size() == 1 && es.size() == 2, "d: one shot, two emissions");
            check(es.stream().allMatch(e -> e.mods().speedMult() == 2.0), "d: both sparks have speed x2");
        }
        // (e) Trigger spell draws the next spell as its payload.
        {
            Run r = hold(BASE, deck("spark_bolt_trigger", "fire_bolt"), 100, 500);
            Emission e = r.shots.get(0).result().emissions().get(0);
            check(r.shots.size() == 1 && e.payload().size() == 1, "e: one shot with one payload spell");
            check(e.payload().get(0).spell().id().equals("fire_bolt"), "e: payload is the fire bolt");
            check(Math.abs(r.totalSpent - 22) < 1e-9, "e: spends 22 mana but spent " + r.totalSpent);
            check(r.readyAgainAt == 30, "e: ready again at 30 but got " + r.readyAgainAt);
            check(r.shots.get(0).result().castSlots().equals(List.of(0, 1)),
                    "e: the shot reports slots 0 and 1 as cast, got " + r.shots.get(0).result().castSlots());
        }
        // (f) Modifiers before a trigger do not leak into its payload.
        {
            Run r = hold(BASE, deck("damage_plus", "spark_bolt_trigger", "spark_bolt"), 100, 500);
            Emission e = r.shots.get(0).result().emissions().get(0);
            check(e.mods().damageAdd() == 3.0, "f: trigger bolt has +3 damage");
            check(e.payload().get(0).mods().damageAdd() == 0.0, "f: payload spark has no bonus");
        }
        // (g) Not enough mana for the last spell: it is skipped and the shot produces nothing.
        {
            Run r = hold(BASE, deck("spark_bolt", "spark_bolt"), 7, 500);
            check(r.sizes().equals(List.of(1, 0)), "g: second shot produces nothing: " + r.sizes());
            check(r.shots.get(1).result().fizzles() == 1, "g: second shot reports one fizzle");
            check(Math.abs(r.totalSpent - 5) < 1e-9, "g: only 5 mana spent");
            check(Math.abs(r.manaLeft - 2) < 1e-9, "g: 2 mana left but got " + r.manaLeft);
        }
        // (g2) An unaffordable spell is skipped and the next spell takes its place in the same shot
        //      (Noita's gun script does this: the skipped card goes to the discard pile).
        {
            Run r = hold(BASE, deck("arcane_orb", "spark_bolt"), 10, 500);
            check(r.sizes().equals(List.of(1)), "g2: one shot with the spark: " + r.sizes());
            check(r.shots.get(0).result().fizzles() == 1, "g2: reports the skipped orb");
            check(r.shots.get(0).result().emissions().get(0).spell().id().equals("spark_bolt"), "g2: the spark fired");
            check(Math.abs(r.totalSpent - 5) < 1e-9, "g2: only 5 mana spent");
        }
        // (h) Regeneration between shots lets the second spell through.
        {
            StaffStats regen = new StaffStats(8, 100, 20, 10, 30, 0); // 1 mana per tick
            Run r = hold(regen, deck("spark_bolt", "spark_bolt"), 5, 500);
            check(r.sizes().equals(List.of(1, 1)), "h: both shots succeed with regen: " + r.sizes());
        }
        // (i) Empty deck does nothing and keeps its mana.
        {
            ShotResult res = Shot.fire(BASE, List.of(), WandState.START, 100);
            check(res.emissions().isEmpty() && !res.reloaded() && res.manaLeft() == 100, "i: empty deck never fires");
        }
        // (j) A modifier at the end of the row wraps around to slot 1 (see the wrap-around checks below).
        {
            Run r = hold(BASE, deck("spark_bolt", "damage_plus"), 100, 500);
            check(r.sizes().equals(List.of(1, 1)), "j: trailing modifier wraps to the spark: " + r.sizes());
            Emission e = r.shots.get(1).result().emissions().get(0);
            check(e.spell().id().equals("spark_bolt") && e.mods().damageAdd() == 3.0, "j: the wrapped spark gets +3 damage");
            check(r.shots.get(1).result().fizzles() == 0, "j: and nothing is counted as a fizzle");
            check(r.readyAgainAt == 40, "j: second shot at 10, then recharge 30: ready at 40 but got " + r.readyAgainAt);
        }
        // (k) Negative delays clamp at zero: the next shot is allowed on the very next tick.
        {
            StaffStats quick = new StaffStats(8, 100, 0, 1, 5, 0);
            Run r = hold(quick, deck("speed_up", "spark_bolt", "spark_bolt"), 100, 500);
            check(r.ticks().equals(List.of(0, 1)), "k: shots at 0 and 1 but got " + r.ticks());
            check(r.readyAgainAt == 6, "k: ready again at 6 but got " + r.readyAgainAt);
            check(r.shots.get(0).result().waitTicks() == 0, "k: engine reports a clamped wait of 0");
        }
        // (l) Modifier stacking and reset between shots.
        {
            Run r = hold(BASE, deck("speed_up", "speed_up", "spark_bolt", "spark_bolt"), 100, 500);
            check(r.ticks().equals(List.of(0, 6)), "l: second shot after 10-2-2=6 ticks but got " + r.ticks());
            check(r.shots.get(0).result().emissions().get(0).mods().speedMult() == 4.0, "l: first spark speed x4");
            check(r.shots.get(1).result().emissions().get(0).mods().speedMult() == 1.0, "l: second spark back to x1");
        }
        // (m) Deck building skips empty and unknown slots.
        {
            check(Spells.deck(List.of("spark_bolt", "", "nope")).size() == 1, "m: only the known spell is kept");
        }
        // (n) Nested triggers.
        {
            Run r = hold(BASE, deck("spark_bolt_trigger", "spark_bolt_trigger", "fire_bolt"), 100, 500);
            Emission outer = r.shots.get(0).result().emissions().get(0);
            Emission inner = outer.payload().get(0);
            check(inner.spell().id().equals("spark_bolt_trigger") && inner.payload().get(0).spell().id().equals("fire_bolt"),
                    "n: trigger payload can itself be a trigger with its own payload");
        }
        // (o) Multicast asking for more spells than remain.
        {
            Run r = hold(BASE, deck("triple_spell", "spark_bolt"), 100, 500);
            check(r.sizes().equals(List.of(1)), "o: triple with one spell left fires just that one");
        }
        // (q) Tier table sanity: higher tiers are strictly better in the ways we promise.
        {
            StaffTier[] t = StaffTier.values();
            boolean ok = true;
            for (int i = 1; i < t.length; i++) {
                StaffStats a = t[i - 1].stats();
                StaffStats b = t[i].stats();
                ok &= b.capacity() > a.capacity() && b.manaMax() > a.manaMax()
                        && b.manaChargePerSec() > a.manaChargePerSec()
                        && b.castDelayTicks() < a.castDelayTicks()
                        && b.rechargeTicks() < a.rechargeTicks()
                        && b.spreadDeg() <= a.spreadDeg();
            }
            check(ok, "q: every tier improves on the one before it");
        }

        // ---- New with one-shot-per-pull casting ----

        // (r) A single pull fires exactly one spell and the staff remembers where it is.
        {
            List<SpellDef> d = deck("spark_bolt", "fire_bolt", "arcane_orb");
            ShotResult s1 = Shot.fire(BASE, d, WandState.START, 100);
            check(s1.emissions().size() == 1 && s1.emissions().get(0).spell().id().equals("spark_bolt"), "r: first pull fires slot 1 only");
            check(s1.next().pos() == 1 && !s1.reloaded(), "r: staff now sits at slot 2");
            ShotResult s2 = Shot.fire(BASE, d, s1.next(), s1.manaLeft());
            check(s2.emissions().get(0).spell().id().equals("fire_bolt") && s2.next().pos() == 2, "r: second pull fires slot 2");
            ShotResult s3 = Shot.fire(BASE, d, s2.next(), s2.manaLeft());
            check(s3.emissions().get(0).spell().id().equals("arcane_orb") && s3.reloaded() && s3.next().pos() == 0,
                    "r: third pull fires slot 3, reloads and goes back to the start");
        }
        // (s) Modifiers affect only the shot they are drawn in, not later pulls.
        {
            List<SpellDef> d = deck("damage_plus", "spark_bolt", "fire_bolt");
            ShotResult s1 = Shot.fire(BASE, d, WandState.START, 100);
            check(s1.emissions().size() == 1 && s1.emissions().get(0).mods().damageAdd() == 3.0, "s: the modifier and its spell fire together");
            check(s1.next().pos() == 2, "s: the staff moved past both");
            ShotResult s2 = Shot.fire(BASE, d, s1.next(), s1.manaLeft());
            check(s2.emissions().get(0).mods().damageAdd() == 0.0, "s: the next pull starts with no modifiers");
        }
        // (t) Recharge changes from spells collect over the pass and are applied when the row runs out.
        {
            SpellDef slow = SpellDef.bolt("slow_test", "Slow Test", 1,
                    new BoltParams(1.0, 10, 1.0, 0.0, 0, "spark")).delays(0, 15);
            List<SpellDef> d = List.of(slow, slow, Spells.SPARK_BOLT);
            ShotResult s1 = Shot.fire(BASE, d, WandState.START, 100);
            check(s1.next().rechargeAcc() == 15, "t: first pull stores +15 recharge");
            ShotResult s2 = Shot.fire(BASE, d, s1.next(), s1.manaLeft());
            check(s2.next().rechargeAcc() == 30, "t: second pull stores +30 in total");
            ShotResult s3 = Shot.fire(BASE, d, s2.next(), s2.manaLeft());
            check(s3.reloaded() && s3.waitTicks() == 30 + 30, "t: reload waits base 30 + collected 30 but got " + s3.waitTicks());
            check(s3.next().equals(WandState.START), "t: the collected recharge resets after the reload");
            ShotResult again = Shot.fire(BASE, d, s3.next(), s3.manaLeft());
            check(again.next().rechargeAcc() == 15, "t: the next pass starts counting from zero");
        }
        // (u) Reloading waits for the longer of the cast delay and the recharge time.
        {
            StaffStats slowCast = new StaffStats(8, 100, 0, 40, 10, 0);
            ShotResult res = Shot.fire(slowCast, deck("spark_bolt"), WandState.START, 100);
            check(res.reloaded() && res.waitTicks() == 40, "u: cast delay 40 beats recharge 10: " + res.waitTicks());
        }
        // (v) A shot can draw more than one spell when asked to.
        {
            List<SpellDef> d = deck("spark_bolt", "fire_bolt", "arcane_orb");
            ShotResult res = Shot.fire(BASE, d, WandState.START, 100, 2);
            check(res.emissions().size() == 2 && res.next().pos() == 2, "v: draw count 2 fires two spells per pull");
        }
        // (w) Editing the row so the saved position falls off the end starts the pass over.
        {
            ShotResult res = Shot.fire(BASE, deck("spark_bolt", "fire_bolt"), new WandState(7, 99), 100);
            check(res.emissions().size() == 1 && res.emissions().get(0).spell().id().equals("spark_bolt"), "w: stale position restarts at slot 1");
            check(res.next().rechargeAcc() == 0, "w: stale recharge is dropped too");
        }
        // (x) If nothing left in the row is affordable the pull fizzles and the staff reloads.
        {
            ShotResult res = Shot.fire(BASE, deck("arcane_orb", "arcane_orb"), WandState.START, 10);
            check(res.emissions().isEmpty() && res.fizzles() == 2 && res.reloaded(), "x: all skipped, nothing fires, staff reloads");
        }
        // (y) A fizzled pull does not spend mana.
        {
            ShotResult res = Shot.fire(BASE, deck("arcane_orb"), WandState.START, 10);
            check(res.manaSpent() == 0.0 && res.manaLeft() == 10.0, "y: no mana is spent on a skipped spell");
        }

        // ---- Wrap-around (Noita's gun script: draw_action refills an empty deck from the discard pile
        //      for draws that spells ask for, and a refill ends the pass) ----

        // (z1) Modifier last: wraps to slot 1, and the pass ends even though slot 2 was not drawn again.
        {
            Run r = hold(BASE, deck("spark_bolt", "fire_bolt", "damage_plus"), 100, 500);
            check(r.sizes().equals(List.of(1, 1, 1)), "z1: three shots of one spell: " + r.sizes());
            ShotResult last = r.shots.get(2).result();
            Emission e = last.emissions().get(0);
            check(e.spell().id().equals("spark_bolt") && e.mods().damageAdd() == 3.0, "z1: the modifier powers up the wrapped spark");
            check(last.reloaded() && last.next().equals(WandState.START), "z1: the wrap ends the pass and the staff goes back to slot 1");
            check(Math.abs(r.totalSpent - 27) < 1e-9, "z1: the wrapped spark costs mana again: 27 spent but got " + r.totalSpent);
        }
        // (z2) Trigger last: its payload wraps to slot 1.
        {
            Run r = hold(BASE, deck("spark_bolt", "spark_bolt_trigger"), 100, 500);
            ShotResult last = r.shots.get(1).result();
            Emission e = last.emissions().get(0);
            check(e.spell().id().equals("spark_bolt_trigger") && e.payload().size() == 1
                    && e.payload().get(0).spell().id().equals("spark_bolt"), "z2: the trigger's payload is the wrapped spark");
            check(last.reloaded(), "z2: and the staff recharges");
            check(last.castSlots().equals(List.of(1, 0)),
                    "z2: cast slots are the trigger then the wrapped slot, got " + last.castSlots());
            check(r.shots.get(0).result().castSlots().equals(List.of(0)), "z2: the first shot cast slot 0 only");
        }
        // (z3) Multicast last: draws both earlier spells.
        {
            Run r = hold(BASE, deck("spark_bolt", "fire_bolt", "double_spell"), 100, 500);
            List<String> ids = r.shots.get(2).result().emissions().stream().map(x -> x.spell().id()).toList();
            check(ids.equals(List.of("spark_bolt", "fire_bolt")), "z3: double spell at the end fires slots 1 and 2: " + ids);
        }
        // (z4) Multicast near the end: takes what is left, then wraps for the rest.
        {
            Run r = hold(BASE, deck("spark_bolt", "fire_bolt", "double_spell", "arcane_orb"), 100, 500);
            List<String> ids = r.shots.get(2).result().emissions().stream().map(x -> x.spell().id()).toList();
            check(ids.equals(List.of("arcane_orb", "spark_bolt")), "z4: the orb, then the wrapped spark: " + ids);
            check(r.shots.size() == 3 && r.shots.get(2).result().reloaded(), "z4: that shot ends the pass");
        }
        // (z5) A spell never draws itself or anything else already in the same shot.
        {
            ShotResult m = Shot.fire(BASE, deck("damage_plus"), WandState.START, 100);
            check(m.emissions().isEmpty() && m.fizzles() == 0 && m.reloaded(), "z5: a lone modifier fires nothing");
            ShotResult d = Shot.fire(BASE, deck("double_spell", "spark_bolt"), WandState.START, 100);
            check(d.emissions().size() == 1, "z5: double spell + spark fires the spark once, not twice: " + d.emissions().size());
        }
        // (z6) The shot's own draw never wraps (draw count 2 with one spell left).
        {
            List<SpellDef> d = deck("spark_bolt", "fire_bolt", "arcane_orb");
            ShotResult s1 = Shot.fire(BASE, d, WandState.START, 100, 2);
            ShotResult s2 = Shot.fire(BASE, d, s1.next(), s1.manaLeft(), 2);
            check(s2.emissions().size() == 1 && s2.emissions().get(0).spell().id().equals("arcane_orb") && s2.reloaded(),
                    "z6: second pull fires only the orb and recharges");
        }
        // (z7) A spell skipped for mana earlier in the same shot comes back with the wrap (and is skipped again).
        {
            Run r = hold(BASE, deck("spark_bolt", "double_spell", "arcane_orb"), 12, 500);
            ShotResult s2 = r.shots.get(1).result();
            List<String> ids = s2.emissions().stream().map(x -> x.spell().id()).toList();
            check(ids.equals(List.of("spark_bolt")), "z7: the double spell's second draw wraps to the spark: " + ids);
            check(s2.fizzles() == 1 && Math.abs(s2.manaLeft()) < 1e-9, "z7: one skip (the orb), all 12 mana used");
        }
        // (z8) After a skip, the search for a replacement does not wrap.
        {
            Run r = hold(BASE, deck("spark_bolt", "damage_plus", "arcane_orb"), 15, 500);
            ShotResult s2 = r.shots.get(1).result();
            check(s2.emissions().isEmpty() && s2.fizzles() == 1 && s2.reloaded(),
                    "z8: modifier, unaffordable orb, no wrap: nothing fires and the staff recharges");
            check(Math.abs(s2.manaLeft() - 5) < 1e-9, "z8: 5 mana left but got " + s2.manaLeft());
        }
        // (z9) Recharge changes of wrapped spells count toward the recharge that follows.
        {
            SpellDef slow = SpellDef.bolt("slow_test", "Slow Test", 1,
                    new BoltParams(1.0, 10, 1.0, 0.0, 0, "spark")).delays(0, 15);
            List<SpellDef> d = List.of(slow, Spells.DAMAGE_PLUS);
            ShotResult s1 = Shot.fire(BASE, d, WandState.START, 100);
            ShotResult s2 = Shot.fire(BASE, d, s1.next(), s1.manaLeft());
            check(s2.reloaded() && s2.waitTicks() == 30 + 15 + 15,
                    "z9: base 30 + 15 (first pull) + 15 (wrapped) = 60 but got " + s2.waitTicks());
        }

        // ---- Second batch of spells (2026-12-13) ----
        // (n1) Add Trigger gives the next projectile a hit trigger; the spell after it becomes the payload.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "spark_bolt", "fire_bolt"), WandState.START, 100);
            check(s.emissions().size() == 1, "n1: one emission, got " + s.emissions().size());
            Emission e = s.emissions().get(0);
            check(e.spell() == Spells.SPARK_BOLT && e.trigger() == TriggerKind.HIT,
                    "n1: the spark carries a hit trigger");
            check(e.payload().size() == 1 && e.payload().get(0).spell() == Spells.FIRE_BOLT,
                    "n1: its payload is the fire bolt");
            check(s.reloaded() && s.castSlots().equals(List.of(0, 1, 2)), "n1: all three slots cast, got " + s.castSlots());
        }
        // (n2) Modifiers between Add Trigger and the projectile still apply to it.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "damage_plus", "spark_bolt", "fire_bolt"),
                    WandState.START, 100);
            Emission e = s.emissions().get(0);
            check(e.trigger() == TriggerKind.HIT && Math.abs(e.mods().damageAdd() - 3.0) < 1e-9
                    && e.payload().size() == 1, "n2: damage plus applies to the triggered spark");
        }
        // (n3) Add Trigger looks past a multicast, which then does nothing: one triggered spark, the orb is still to come.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "double_spell", "spark_bolt", "fire_bolt", "arcane_orb"),
                    WandState.START, 100);
            check(s.emissions().size() == 1 && s.emissions().get(0).trigger() == TriggerKind.HIT
                    && s.emissions().get(0).payload().size() == 1, "n3: one triggered spark with one payload");
            check(!s.reloaded() && s.next().pos() == 4 && s.waitTicks() == 10,
                    "n3: the double spell adds no delay and the orb is next, got pos " + s.next().pos());
            check(s.castSlots().equals(List.of(0, 2, 3)), "n3: the double spell isn't shown as cast: " + s.castSlots());
            // Only one projectile gets the trigger: in a double spell around it, the second one is ordinary.
            ShotResult d = Shot.fire(BASE, deck("double_spell", "add_trigger", "spark_bolt", "fire_bolt", "arcane_orb"),
                    WandState.START, 100);
            List<TriggerKind> kinds = d.emissions().stream().map(Emission::trigger).toList();
            check(kinds.equals(List.of(TriggerKind.HIT, TriggerKind.NONE)),
                    "n3: first projectile triggered, second not: " + kinds);
        }
        // (n4) A "with timer" spell has a timer trigger and draws the next spell as its payload.
        {
            ShotResult s = Shot.fire(BASE, deck("spark_bolt_timer", "fire_bolt"), WandState.START, 100);
            Emission e = s.emissions().get(0);
            check(e.trigger() == TriggerKind.TIMER && e.payload().size() == 1, "n4: timer spark with a payload");
            ShotResult t2 = Shot.fire(BASE, deck("add_timer", "spark_bolt", "fire_bolt"), WandState.START, 100);
            check(t2.emissions().get(0).trigger() == TriggerKind.TIMER, "n4: Add Timer gives a timer trigger");
        }
        // (n5) An added trigger replaces the spell's own.
        {
            ShotResult s = Shot.fire(BASE, deck("add_timer", "spark_bolt_trigger", "fire_bolt"), WandState.START, 100);
            check(s.emissions().get(0).trigger() == TriggerKind.TIMER && s.emissions().get(0).payload().size() == 1,
                    "n5: the added timer replaces the hit trigger");
        }
        // (n6) The chainsaw resets the cast delay, the staff's own (10) and earlier spells' included.
        {
            ShotResult s = Shot.fire(BASE, deck("damage_plus", "chainsaw", "spark_bolt"), WandState.START, 100);
            check(!s.reloaded() && s.waitTicks() == 0, "n6: wait 0 after a chainsaw, got " + s.waitTicks());
            ShotResult s2 = Shot.fire(BASE, deck("chainsaw", "damage_plus", "spark_bolt", "fire_bolt"),
                    WandState.START, 100);
            check(s2.waitTicks() == 0, "n6: chainsaw alone: wait 0, got " + s2.waitTicks());
            // It also shortens the recharge and adds spread, to itself and to what follows it in the shot.
            ShotResult s3 = Shot.fire(BASE, deck("double_spell", "chainsaw", "spark_bolt"), WandState.START, 100);
            check(s3.reloaded() && s3.waitTicks() == 30 - 4, "n6: recharge 30 - 4, got " + s3.waitTicks());
            check(s3.emissions().size() == 2 && s3.emissions().stream()
                    .allMatch(e -> Math.abs(e.mods().spreadAddDeg() - 4.0) < 1e-9), "n6: the chainsaw adds 4 spread");
        }
        // (n7) Add Mana gives mana: with 0 mana it pays for the spark after it.
        {
            ShotResult s = Shot.fire(BASE, deck("add_mana", "spark_bolt", "fire_bolt"), WandState.START, 0);
            check(s.emissions().size() == 1 && s.fizzles() == 0 && Math.abs(s.manaLeft() - 25) < 1e-9,
                    "n7: 0 + 30 - 5 = 25 mana left, got " + s.manaLeft());
            check(s.waitTicks() == 10 + 4, "n7: add mana adds 4 ticks of cast delay, got " + s.waitTicks());
        }
        // (n8) Scatter spells cast several spells with extra spread; modifiers stack on them.
        {
            ShotResult s = Shot.fire(BASE, deck("triple_scatter", "spark_bolt", "spark_bolt", "spark_bolt"),
                    WandState.START, 100);
            check(s.emissions().size() == 3 && s.emissions().stream()
                    .allMatch(e -> Math.abs(e.mods().spreadAddDeg() - 20.0) < 1e-9), "n8: three sparks, +20 spread");
            ShotResult q = Shot.fire(BASE, deck("quadruple_spell", "spark_bolt", "spark_bolt", "spark_bolt",
                    "spark_bolt"), WandState.START, 100);
            check(q.emissions().size() == 4, "n8: quadruple spell casts four");
        }
        // (n9) New modifiers reach the projectile and stack.
        {
            ShotResult s = Shot.fire(BASE, deck("bounce", "bounce", "homing", "critical_plus", "critical_plus",
                    "fire_trail", "explosive_projectile", "accelerating_shot", "spark_bolt"), WandState.START, 1000);
            Mods m = s.emissions().get(0).mods();
            check(m.bounces() == 20 && m.homing() > 0 && Math.abs(m.critChance() - 0.30) < 1e-9 && m.fireTrail()
                    && m.explosionAdd() > 0 && m.accel() > 1.0, "n9: bounce x2, homing, crit x2, trail, explosion, accel");
        }

        // ---- Add Trigger as in Noita (2026-12-27) ----
        // (o1) The spells it looks past and the projectile cost no mana; only it and the payload are paid.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "damage_plus", "arcane_orb", "spark_bolt"),
                    WandState.START, 15);
            check(s.emissions().size() == 1 && s.fizzles() == 0 && Math.abs(s.manaSpent() - 15) < 1e-9
                    && s.emissions().get(0).payload().size() == 1, "o1: 10 + 5 mana spent, got " + s.manaSpent());
            // The modifier's delay (2) counts, the orb's own (6) doesn't. The last shot waits for the recharge (30), so
            // measure with a spell left over.
            ShotResult t = Shot.fire(BASE, deck("add_trigger", "damage_plus", "arcane_orb", "spark_bolt", "spark_bolt"),
                    WandState.START, 100);
            check(!t.reloaded() && t.waitTicks() == 10 + 2, "o1: the orb's delay isn't added, got " + t.waitTicks());
        }
        // (o2) The fired projectile isn't played: a chainsaw fired this way doesn't reset the cast delay or add spread.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "chainsaw", "spark_bolt", "spark_bolt"),
                    WandState.START, 100);
            check(s.waitTicks() == 10 && s.emissions().get(0).mods().spreadAddDeg() == 0.0,
                    "o2: delay stays 10, got " + s.waitTicks());
        }
        // (o3) Nothing castable left for a payload: an ordinary, still unpaid shot with the spell's own delay.
        {
            ShotResult s = Shot.fire(BASE, deck("spark_bolt", "add_trigger", "arcane_orb", "damage_plus"),
                    new WandState(1, 0), 10);
            check(s.emissions().size() == 1 && s.emissions().get(0).spell() == Spells.ARCANE_ORB
                    && s.emissions().get(0).trigger() == TriggerKind.NONE && s.emissions().get(0).payload().isEmpty(),
                    "o3: a plain orb, no payload taken from the start of the row");
            check(Math.abs(s.manaSpent() - 10) < 1e-9 && s.waitTicks() == 10 + 6 && !s.reloaded()
                    && s.next().pos() == 3, "o3: 10 mana, wait 16, damage plus next; got " + s.waitTicks());
            // A spell with its own trigger is ordinary too: its trigger has nothing to cast.
            ShotResult t = Shot.fire(BASE, deck("add_timer", "spark_bolt_trigger"), WandState.START, 100);
            check(t.emissions().size() == 1 && t.emissions().get(0).payload().isEmpty(), "o3: no payload to draw");
        }
        // (o4) No projectile ahead: it fires nothing and never wraps to look for one.
        {
            ShotResult s = Shot.fire(BASE, deck("spark_bolt", "add_trigger"), new WandState(1, 0), 100);
            check(s.emissions().isEmpty() && s.reloaded() && Math.abs(s.manaSpent() - 10) < 1e-9,
                    "o4: add trigger at the end of the row fires nothing");
            ShotResult t = Shot.fire(BASE, deck("spark_bolt", "add_trigger", "damage_plus"), new WandState(1, 0), 100);
            check(t.emissions().isEmpty() && !t.reloaded() && t.next().pos() == 2 && t.waitTicks() == 10 + 2,
                    "o4: the modifier it looked at stays in the row, got pos " + t.next().pos());
        }
        // (o5) A second Add Trigger in between does nothing; the first one's trigger is used.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "add_timer", "spark_bolt", "fire_bolt"),
                    WandState.START, 22);
            check(s.emissions().size() == 1 && s.emissions().get(0).trigger() == TriggerKind.HIT
                    && Math.abs(s.manaSpent() - 22) < 1e-9, "o5: hit trigger, add timer unpaid; spent " + s.manaSpent());
        }
        // (o6) What it set aside can come back in the same shot when the payload wraps.
        {
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "spark_bolt", "double_spell", "fire_bolt"),
                    WandState.START, 100);
            List<SpellDef> payload = s.emissions().get(0).payload().stream().map(Emission::spell).toList();
            check(s.reloaded() && payload.equals(List.of(Spells.FIRE_BOLT, Spells.SPARK_BOLT)),
                    "o6: the double spell's second draw is the spark again");
        }
        // (p1) Whose explosion hurts the caster: bombs and fire bolts, nothing else, also after a modifier.
        {
            List<String> hurts = Spells.all().stream().filter(d -> d.bolt() != null && d.bolt().blastHurtsCaster())
                    .map(SpellDef::id).toList();
            check(hurts.equals(SpellListSelfTest.HURT_THEIR_CASTER), "p1: blasts that hurt you: " + hurts);
            BoltParams b = Spells.BOMB.bolt().bounce(1).explode(2.0, false).effect(BoltParams.Effect.DIG, 1.0);
            check(b.blastHurtsCaster(), "p1: changing a bolt's numbers keeps the setting");
        }

        // ---- One set of values per shot, as in Noita (2026-12-27) ----
        // (p2) A modifier changes every projectile of its shot, also one drawn before it, and nothing in the next shot.
        {
            List<SpellDef> d = deck("double_spell", "spark_bolt", "damage_plus", "spark_bolt", "spark_bolt");
            ShotResult s = Shot.fire(BASE, d, WandState.START, 100);
            check(s.emissions().size() == 2 && s.emissions().stream().allMatch(e -> e.mods().damageAdd() == 3.0),
                    "p2: both sparks get +3 damage");
            ShotResult t = Shot.fire(BASE, d, s.next(), s.manaLeft());
            check(t.emissions().get(0).mods().equals(Mods.NONE), "p2: the next shot starts clean");
            ShotResult c = Shot.fire(BASE, deck("double_spell", "spark_bolt", "chainsaw"), WandState.START, 100);
            check(c.emissions().stream().allMatch(e -> e.mods().spreadAddDeg() == 4.0),
                    "p2: the chainsaw's spread reaches the spark before it");
        }
        // (p3) A payload is a shot of its own: modifiers don't cross in either direction, however late they are drawn.
        {
            ShotResult s = Shot.fire(BASE, deck("double_spell", "spark_bolt_trigger", "speed_up", "fire_bolt",
                    "damage_plus", "spark_bolt"), WandState.START, 100);
            Emission outer = s.emissions().get(0);
            Mods inner = outer.payload().get(0).mods();
            check(s.emissions().size() == 2 && outer.mods().damageAdd() == 3.0 && outer.mods().speedMult() == 1.0,
                    "p3: the trigger bolt gets the late +3 damage, not its payload's speed");
            check(inner.speedMult() == 2.0 && inner.damageAdd() == 0.0, "p3: the payload keeps its own speed only");
        }
        // (p4) The cast delay of payload spells, or a reset of it, doesn't count for the staff; their recharge does.
        {
            ShotResult s = Shot.fire(BASE, deck("spark_bolt_trigger", "damage_plus", "arcane_orb", "spark_bolt"),
                    WandState.START, 100);
            check(!s.reloaded() && s.waitTicks() == 10, "p4: wait 10 with a slow payload, got " + s.waitTicks());
            ShotResult t = Shot.fire(BASE, deck("damage_plus", "spark_bolt_trigger", "chainsaw", "spark_bolt"),
                    WandState.START, 100);
            check(!t.reloaded() && t.waitTicks() == 10 + 2, "p4: a chainsaw payload resets nothing, got " + t.waitTicks());
            ShotResult u = Shot.fire(BASE, deck("spark_bolt_trigger", "chainsaw"), WandState.START, 100);
            check(u.reloaded() && u.waitTicks() == 30 - 4, "p4: its recharge change counts, got " + u.waitTicks());
        }
        // (c1) Caster rules (perks): the starting modifiers reach the shot and its payload.
        {
            ShotRules crit = new ShotRules(Mods.NONE.addCrit(0.1), m -> m, 0, 0);
            ShotResult s = Shot.fire(BASE, deck("critical_plus", "spark_bolt_trigger", "fire_bolt"), WandState.START, 100,
                    1, crit);
            Emission e = s.emissions().get(0);
            check(Math.abs(e.mods().critChance() - 0.25) < 1e-9, "c1: 10 + 15 points on the trigger bolt");
            check(Math.abs(e.payload().get(0).mods().critChance() - 0.10) < 1e-9, "c1: 10 points on the payload");
        }
        // (c2) A change per projectile adds up over the shot and reaches all of it; a payload counts for itself.
        {
            ShotRules push = new ShotRules(Mods.NONE, m -> m.addKnockback(0.5), 0, 0);
            ShotResult two = Shot.fire(BASE, deck("double_spell", "spark_bolt", "fire_bolt"), WandState.START, 100, 1, push);
            check(two.emissions().size() == 2 && two.emissions().stream().allMatch(e -> e.mods().knockback() == 1.0),
                    "c2: both projectiles of a double spell get it twice");
            Emission t = Shot.fire(BASE, deck("spark_bolt_trigger", "fire_bolt"), WandState.START, 100, 1, push)
                    .emissions().get(0);
            check(t.mods().knockback() == 0.5 && t.payload().get(0).mods().knockback() == 0.5,
                    "c2: once for the trigger bolt, once for its payload");
        }
        // (c3) A projectile fired by Add Trigger is not played, so nothing per projectile happens for it.
        {
            ShotRules push = new ShotRules(Mods.NONE, m -> m.addKnockback(0.5), 5, 1);
            ShotResult s = Shot.fire(BASE, deck("add_trigger", "spark_bolt", "fire_bolt"), WandState.START, 100, 1, push);
            Emission e = s.emissions().get(0);
            check(s.emissions().size() == 1 && e.mods().knockback() == 0.0 && s.waitTicks() == 30,
                    "c3: the triggered spark is left alone");
            check(e.payload().size() == 2 && e.payload().get(0).mods().knockback() == 0.5, "c3: its payload is played");
        }
        // (c4) Extra cast delay counts per projectile played, not for payloads, and comes after a chainsaw's reset.
        {
            ShotRules slow = new ShotRules(Mods.NONE, m -> m, 1, 0);
            ShotResult two = Shot.fire(BASE, deck("double_spell", "spark_bolt", "spark_bolt", "spark_bolt"),
                    WandState.START, 100, 1, slow);
            check(two.waitTicks() == 10 + 2 + 2, "c4: two projectiles, +2 ticks, got " + two.waitTicks());
            ShotResult t = Shot.fire(BASE, deck("spark_bolt_trigger", "spark_bolt", "spark_bolt"), WandState.START, 100,
                    1, slow);
            check(t.waitTicks() == 10 + 1, "c4: the payload adds nothing, got " + t.waitTicks());
            ShotResult saw = Shot.fire(BASE, deck("chainsaw", "spark_bolt"), WandState.START, 100, 1, slow);
            check(saw.waitTicks() == 1, "c4: a chainsaw then waits 1, got " + saw.waitTicks());
        }
        // (c5) A repeat fires the projectile again for free, its own cast delay included, without using up a spell.
        {
            ShotRules again = new ShotRules(Mods.NONE, m -> m.addKnockback(0.5), 0, 1);
            ShotResult s = Shot.fire(BASE, deck("fire_bolt", "spark_bolt"), WandState.START, 100, 1, again);
            check(s.emissions().size() == 2 && s.manaLeft() == 88 && s.next().pos() == 1 && s.castSlots().equals(List.of(0)),
                    "c5: two fire bolts for the mana of one");
            check(s.waitTicks() == 10 + 3 + 3, "c5: the fire bolt's delay counts twice, got " + s.waitTicks());
            check(s.emissions().get(1).mods().knockback() == 0.5, "c5: a repeat is not another projectile played");
        }
        // (c6) After a trigger the repeat is the payload's last spell, fired from the staff.
        {
            ShotRules again = new ShotRules(Mods.NONE, m -> m, 0, 1);
            ShotResult s = Shot.fire(BASE, deck("spark_bolt_trigger", "fire_bolt", "arcane_orb"), WandState.START, 100, 1,
                    again);
            List<String> fired = s.emissions().stream().map(e -> e.spell().id()).toList();
            check(fired.equals(List.of("spark_bolt_trigger", "fire_bolt")), "c6: trigger, then its payload spell: " + fired);
            check(s.emissions().get(0).payload().size() == 2, "c6: the payload itself is doubled too");
        }

        staffStats();
        shuffle();
        alwaysCast();
        limitedUses();
        foundStaffs();
        spellSearch();
        rowChanges();
        SpellListSelfTest.run(EngineSelfTest::check);
        formations();
        numberModifiers();
        paths();
        requirements();
        copies();
        splits();
        refresh();
        randomSpells();
        moreOfNext();
        prices();
        extras();

        System.out.println("engine self-test: " + checks + " checks, " + failures + " failures");
        System.exit(failures == 0 ? 0 : 1);
    }
}
