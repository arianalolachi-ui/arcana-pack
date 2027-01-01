package dev.arcana.materials.sim;

import static dev.arcana.materials.sim.Material.ACID;
import static dev.arcana.materials.sim.Material.AIR;
import static dev.arcana.materials.sim.Material.BLOOD;
import static dev.arcana.materials.sim.Material.EARTH;
import static dev.arcana.materials.sim.Material.FLAME;
import static dev.arcana.materials.sim.Material.FUMES;
import static dev.arcana.materials.sim.Material.GUNPOWDER;
import static dev.arcana.materials.sim.Material.LAVA;
import static dev.arcana.materials.sim.Material.OIL;
import static dev.arcana.materials.sim.Material.ROCK;
import static dev.arcana.materials.sim.Material.SAND;
import static dev.arcana.materials.sim.Material.SLIME;
import static dev.arcana.materials.sim.Material.SLUDGE;
import static dev.arcana.materials.sim.Material.SMOKE;
import static dev.arcana.materials.sim.Material.STEAM;
import static dev.arcana.materials.sim.Material.TAINTED_ROCK;
import static dev.arcana.materials.sim.Material.WALL;
import static dev.arcana.materials.sim.Material.WATER;

/**
 * Plain-Java checks for the material simulation. No JUnit, no Minecraft.
 * Run from the repo root (any JDK 21+):
 *   javac -d /tmp/arcana-sim materials/src/main/java/dev/arcana/materials/sim/*.java \
 *         materials/src/test/java/dev/arcana/materials/sim/*.java
 *   java -cp /tmp/arcana-sim dev.arcana.materials.sim.SimSelfTest
 */
public final class SimSelfTest {
    private static int checks = 0;
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static MaterialSim start(FakeWorld world) {
        MaterialSim sim = new MaterialSim(world, 12345);
        world.wakeAll(sim);
        return sim;
    }

    private static void tick(FakeWorld world, MaterialSim sim) {
        sim.tick(TickBudget.unlimited(), MaterialSim.Area.EVERYWHERE);
        world.sync(sim);
    }

    /** Ticks until nothing moves. Returns the ticks it took, or -1 if it was still moving after {@code max}. */
    private static int settle(FakeWorld world, MaterialSim sim, int max) {
        for (int t = 0; t < max; t++) {
            tick(world, sim);
            if (sim.asleep()) {
                return t;
            }
        }
        return -1;
    }

    /** Checks the grid and the world hold the same cells. */
    private static boolean same(FakeWorld world, MaterialSim sim) {
        for (int y = world.y0; y < world.y0 + world.h; y++) {
            for (int z = world.z0; z < world.z0 + world.d; z++) {
                for (int x = world.x0; x < world.x0 + world.w; x++) {
                    if (sim.get(x, y, z) != world.get(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static void main(String[] args) {
        powders();
        liquids();
        gasesAndFire();
        lava();
        acid();
        blackPowder();
        sludgeBloodAndSlime();
        firstLayers();
        stains();
        magic();
        flasks();
        pools();
        electricity();
        cold();
        building();
        swimming();
        sleepingAndWaking();
        crossingSections();
        budgets();
        world();
        boxes();
        System.out.println("sim self-test: " + checks + " checks, " + failures + " failures");
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void swimming() {
        check(Swim.keeps(0.0) == 1.0 && Swim.keeps(0.05) == 1.0, "a puddle slows nobody");
        check(Swim.keeps(0.2) > Swim.keeps(0.4) && Swim.keeps(0.4) == Swim.keeps(1.0), "the deeper the slower, up to a point");
        // On the ground 0.546 of the speed is left each tick, in the air 0.91, in Minecraft.
        double wades = (1 - 0.546) / (1 - 0.546 * Swim.keeps(1.0));
        double swims = (1 - 0.91) / (1 - 0.91 * Swim.keeps(1.0));
        check(wades > 0.8 && wades < 0.9, "wading is a little slower than walking: " + wades);
        check(swims > 0.35 && swims < 0.5, "swimming about half as fast as flying: " + swims);

        // A player let go deep under water, and one dropped into it: both end floating with the head out.
        for (double from : new double[]{-6.0, 4.0}) {
            double y = from;
            double v = 0;
            double least = 0;
            for (int t = 0; t < 400; t++) {
                y += v;
                least = Math.min(least, y);
                double share = Math.clamp(-y / 1.8, 0.0, 1.0); // the water's surface is at 0
                v = (v - 0.08) * 0.98;
                if (share >= Swim.LEAST) {
                    v = (v + Swim.lift(share, 0.0784, Swim.FLOATS)) * Swim.keeps(share);
                }
            }
            check(y < -1.0 && y > -1.6 && Math.abs(v) < 0.02, "a player floats, from " + from + ": feet at " + y + ", speed " + v);
            check(least > -7, "and is not pulled down, " + least);
        }
        double down = 0;
        double mage = 0;
        double up = 0;
        for (int t = 0; t < 100; t++) {
            down = ((down - 0.08) * 0.98 + Swim.lift(1, 0.0784, Swim.DIVES)) * Swim.keeps(1);
            mage = ((mage - 0.08) * 0.98 + Swim.lift(1, 0.0784, Swim.HOVERS)) * Swim.keeps(1);
            up = ((up - 0.08) * 0.98 + Swim.lift(1, 0.0784, Swim.FLOATS)) * Swim.keeps(1);
        }
        check(down < -0.05 && down > -0.3, "who sneaks sinks: " + down);
        check(up > 0.05 && up < 0.3, "who doesn't rises: " + up);
        check(Math.abs(mage) < 1.0e-9, "mages hover: " + mage);
        check(!Swim.climbs(1 / 1.8, true) && Swim.climbs(1 / 1.8, false) && Swim.climbs(0.9, true) && !Swim.climbs(0.1, false),
                "an edge helps up who floats or stands deep, not who stands in the shallows");

        check(Swim.push(8, 7) == 0 && Swim.push(3, 5) == 0 && Swim.push(8, -1) == 0, "resting liquid and walls push nobody");
        check(Swim.push(8, 0) == Swim.CARRIES && Swim.push(8, 4) > 0 && Swim.push(8, 6) < Swim.push(8, 5), "the steeper the harder");
    }

    private static void building() {
        // Cement poured from above: it doesn't set in the air, lies in a heap, and all of it sets.
        FakeWorld w = new FakeWorld(0, 0, 0, 12, 24, 12);
        w.fill(4, 18, 4, 3, 3, 3, Material.CEMENT); // 27
        MaterialSim sim = start(w);
        for (int t = 0; t < 40; t++) {
            tick(w, sim);
        }
        int early = 0;
        for (int y = 6; y < 24; y++) {
            for (int x = 0; x < 12; x++) {
                for (int z = 0; z < 12; z++) {
                    early += w.get(x, y, z) == Material.CONCRETE.id() ? 1 : 0;
                }
            }
        }
        check(early == 0, "nothing sets as it falls, " + early);
        int ticks = settle(w, sim, 6000);
        int set = w.count(Material.CONCRETE);
        check(ticks > 100 && ticks < 3000 && w.amount(Material.CEMENT) == 0, "then it sets, after " + ticks);
        check(set >= 18 && set <= 34, "as much as was poured, give or take the thin edges: " + set + " of 27");

        int thick = 0;
        int wide = 0;
        for (Material m : new Material[]{Material.CEMENT, WATER}) {
            FakeWorld v = new FakeWorld(0, 0, 0, 24, 12, 24);
            v.fill(11, 0, 11, 2, 4, 2, m);
            MaterialSim runs = start(v);
            for (int t = 0; t < 30; t++) {
                tick(v, runs);
            }
            int covers = 0;
            for (int x = 0; x < 24; x++) {
                for (int z = 0; z < 24; z++) {
                    covers += v.get(x, 0, z) != Material.AIR.id() ? 1 : 0;
                }
            }
            thick = m == WATER ? thick : covers;
            wide = covers;
        }
        check(thick * 2 < wide, "it heaps where water runs: covers " + thick + " against " + wide);

        // Under water, out of the air, it uses the water up.
        w = new FakeWorld(0, 0, 0, 5, 8, 5);
        w.fill(0, 0, 0, 5, 1, 5, Material.CEMENT);
        w.fill(0, 1, 0, 5, 2, 5, WATER);
        sim = start(w);
        settle(w, sim, 20000);
        check(w.count(Material.CONCRETE) == 25 && w.amount(WATER) < 50 && w.amount(WATER) >= 25, "it sets in water: "
                + w.count(Material.CONCRETE) + ", water " + w.amount(WATER));
        // Sealed in, it keeps, and rests.
        w = new FakeWorld(0, 0, 0, 3, 3, 3);
        w.fill(0, 0, 0, 3, 3, 3, Material.CEMENT);
        sim = start(w);
        check(settle(w, sim, 200) >= 0 && w.count(Material.CEMENT) == 27, "sealed cement keeps");
        check(meltsWith(Material.CEMENT, ROCK), "molten rock bakes it to rock");

        // Glue hardly runs, and burns away, some of it to foul gas.
        w = new FakeWorld(0, 0, 0, 16, 8, 16);
        w.fill(7, 0, 7, 2, 3, 2, Material.GLUE);
        sim = start(w);
        check(settle(w, sim, 5000) >= 0 && w.amount(Material.GLUE) == 12, "glue stays glue");
        w.fill(6, 1, 6, 4, 1, 4, FLAME);
        w.wakeAll(sim);
        boolean foul = false;
        for (int t = 0; t < 400; t++) {
            tick(w, sim);
            foul |= w.count(Material.TOXIC_GAS) > 0;
        }
        check(foul && w.amount(Material.GLUE) < 6, "it burns to foul gas, " + w.amount(Material.GLUE) + " left");

        // Gold is the heaviest powder there is.
        w = new FakeWorld(0, 0, 0, 4, 10, 4);
        w.fill(0, 0, 0, 4, 2, 4, WATER);
        w.fill(0, 6, 0, 4, 1, 4, Material.GOLD);
        sim = start(w);
        settle(w, sim, 2000);
        check(layerIs(w, 0, Material.GOLD) && w.amount(WATER) == 32, "gold sinks");
        for (Material m : new Material[]{Material.GOLD, Material.CEMENT, Material.CONCRETE}) {
            check(Reaction.of(ACID.id(), m.id()) != null, "acid eats " + m);
        }
        check(Reaction.isImpure(Material.GLUE) && Reaction.isImpure(Material.CEMENT) && !Reaction.isImpure(Material.GOLD), "what is impure");
        check(Swim.STICKS < Swim.KEEPS, "glue holds more than any other liquid");
    }

    private static void cold() {
        for (Material m : Material.values()) {
            Material f = m.frozen();
            check(!m.isIce() || m.thawed().frozen() == m && !m.moves(), "ice melts into what it was made of: " + m);
            check(f == null || !f.isIce() || f.thawed() == m || m == Material.RIME, "and what freezes comes back: " + m);
            check(!m.isMagic() && m != OIL && m != Material.SPIRITS || f == null, "this never freezes: " + m);
        }
        check(LAVA.frozen() == ROCK && FLAME.frozen() == Material.AIR && ROCK.thawed() == null, "molten rock sets for good, fire goes out");

        // Ice is still: a block of it hangs where it is, and nothing is awake.
        FakeWorld w = new FakeWorld(0, 0, 0, 8, 10, 8);
        w.fill(2, 4, 2, 3, 2, 3, Material.ICE);
        MaterialSim sim = start(w);
        check(settle(w, sim, 50) >= 0 && w.count(Material.ICE) == 18, "ice stays");
        w.fill(0, 0, 0, 8, 2, 8, WATER);
        w.wakeAll(sim);
        settle(w, sim, 5000);
        check(w.count(Material.ICE) == 18 && w.amount(WATER) == 128, "water beside it leaves it alone");

        // Fire melts it, block by block, and loses a flame for each.
        for (Material ice : Material.values()) {
            if (!ice.isIce() || ice == Material.ACID_ICE) {
                continue;
            }
            w = new FakeWorld(0, 0, 0, 6, 8, 6);
            w.fill(0, 0, 0, 6, 1, 6, ice);
            w.fill(0, 1, 0, 6, 1, 6, FLAME);
            sim = start(w);
            settle(w, sim, 5000);
            check(w.count(FLAME) == 0 && w.count(ice) < 36 && w.count(ice) + w.amount(ice.thawed()) == 36,
                    "fire melts " + ice + ", " + w.count(ice) + " of 36 left");
        }
        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 1, 6, Material.ICE);
        w.fill(0, 1, 0, 6, 1, 6, LAVA);
        sim = start(w);
        settle(w, sim, 20000);
        check(w.count(Material.ICE) < 6 && w.count(ROCK) > 20, "molten rock melts it and cools, " + w.count(ROCK) + " rock");

        // The freezing liquid: a little of it takes the skin of a pool, and is gone in a while.
        w = new FakeWorld(0, 0, 0, 10, 12, 10);
        w.fill(0, 0, 0, 10, 3, 10, WATER);
        w.fill(4, 3, 4, 2, 1, 2, Material.RIME);
        sim = start(w);
        boolean mist = false;
        for (int t = 0; t < 200; t++) {
            tick(w, sim);
            mist |= w.count(Material.COLD_VAPOUR) > 0;
        }
        int ice = w.count(Material.ICE);
        check(ice >= 4 && ice < 200, "it freezes water, " + ice + " of 300");
        check(settle(w, sim, 20000) >= 0 && w.count(Material.RIME) == 0 && w.count(Material.COLD_VAPOUR) == 0 && mist, "and boils off");
        check(w.count(Material.ICE) + w.amount(WATER) == 300, "no water is lost, "
                + (w.count(Material.ICE) + w.amount(WATER)));
        check(meltsWith(Material.RIME, ROCK), "it cools molten rock");
        check(Contact.perSecond(Material.RIME) > 0 && Contact.perSecond(Material.COLD_VAPOUR) > 0
                && Contact.perSecond(Material.ICE) == 0, "touching it hurts, plain ice doesn't");
        Stomach s = new Stomach();
        s.swallow(Material.RIME, 4);
        check(s.left(Stomach.Effect.FREEZING) > 0, "drinking it is a bad idea");
    }

    private static void electricity() {
        for (Material m : Material.values()) {
            check(m.conducts() == (m.kind() == Material.Kind.LIQUID && m != OIL && m != Material.GLUE
                    || m == Material.COPPER || m == Material.GOLD), "who conducts: " + m);
        }
        // A wire of 30 cells round a corner, and one that isn't joined to it.
        java.util.Set<String> wire = new java.util.HashSet<>();
        for (int i = 0; i < 20; i++) {
            wire.add(i + ",0,0");
            wire.add("19,0," + i % 11);
            wire.add(i + ",2,0");
        }
        java.util.List<String> reached = new java.util.ArrayList<>();
        boolean[] joined = {true};
        Current.Wire conducts = (x, y, z) -> wire.contains(x + "," + y + "," + z);
        Current.Path path = (x, y, z, fx, fy, fz) -> {
            joined[0] &= reached.isEmpty() ? x == fx && y == fy && z == fz
                    : Math.abs(x - fx) + Math.abs(y - fy) + Math.abs(z - fz) == 1 && reached.contains(fx + "," + fy + "," + fz);
            reached.add(x + "," + y + "," + z);
        };
        Current c = new Current(0, 0, 0, 100, 1);
        check(c.run(7, conducts, path) == 7 && reached.size() == 7 && !c.isOver(), "it runs so many cells at a time");
        check(reached.contains("6,0,0"), "along a wire it goes straight on");
        c.run(1000, conducts, path);
        check(c.isOver() && reached.size() == 30 && new java.util.HashSet<>(reached).size() == 30, "all of the wire, each cell once: " + reached.size());
        check(joined[0], "every cell is next to the one it came from");
        check(reached.stream().noneMatch(s -> s.contains(",2,")), "not over a gap");
        check(c.run(10, conducts, path) == 0, "and then it is over");

        // A cut wire carries it no further, even when it is cut while it runs.
        reached.clear();
        c = new Current(0, 0, 0, 100, 1);
        c.run(5, conducts, path);
        wire.remove("5,0,0");
        c.run(100, conducts, path);
        check(c.isOver() && reached.size() == 5, "a cut wire stops it, got " + reached.size());
        check(new Current(0, 9, 0, 100, 1).run(100, conducts, path) == 0, "nothing starts where nothing conducts");

        // A wide pool: the energy is the bound, however big it is, and it runs in threads that still stay around.
        for (int seed = 1; seed <= 20; seed++) {
            int[] looked = {0};
            int[] far = {0};
            int[] n = {0};
            c = new Current(5, 5, 5, 240, seed);
            while (!c.isOver()) {
                c.run(40, (x, y, z) -> {
                    looked[0]++;
                    return y >= 4 && y <= 5;
                }, (x, y, z, fx, fy, fz) -> {
                    n[0]++;
                    far[0] = Math.max(far[0], Math.max(Math.abs(x - 5), Math.abs(z - 5)));
                });
            }
            check(n[0] == 240, "it uses up its energy: " + n[0]);
            check(looked[0] < 240 * 7, "a few looks for each cell: " + looked[0]);
            check(far[0] >= 6 && far[0] <= 120, "it gets about in a pool: " + far[0]);
        }
        int[] n = {0};
        new Current(0, 0, 0, 1_000_000, 3).run(1_000_000, (x, y, z) -> true, (x, y, z, fx, fy, fz) -> n[0]++);
        check(n[0] == Current.MOST_ENERGY, "nothing has more energy than the most: " + n[0]);
        n[0] = 0;
        new Current(-3000, -60, 90000, 5000, 4).run(5000, (x, y, z) -> y == -60 && z == 90000 && x <= -3000, (x, y, z, fx, fy, fz) -> n[0] = x);
        check(n[0] == -3000 - Current.MOST_ENERGY + 1, "along a straight wire as far as its energy goes: " + n[0]);
    }

    private static void powders() {
        // One grain, across a section border in y and in negative coordinates.
        FakeWorld w = new FakeWorld(-8, -20, -8, 8, 40, 8);
        w.set(-4, 10, -4, SAND);
        MaterialSim sim = start(w);
        tick(w, sim);
        check(w.get(-4, 9, -4) == SAND.id() && w.get(-4, 10, -4) == AIR.id(), "a grain falls one block per tick");
        int ticks = settle(w, sim, 200);
        check(w.get(-4, -20, -4) == SAND.id(), "a grain falls to the floor across section borders");
        check(ticks > 0 && ticks < 40, "a landed grain goes to sleep, took " + ticks);

        // A solid column falls as one piece: only its ends change in the world.
        w = new FakeWorld(0, 0, 0, 1, 64, 1);
        w.fill(0, 30, 0, 1, 20, 1, SAND);
        sim = start(w);
        tick(w, sim);
        boolean whole = true;
        for (int y = 29; y < 49; y++) {
            whole &= w.get(0, y, 0) == SAND.id();
        }
        check(whole, "a column falls without gaps, also across a section border");
        check(w.writes == 2, "a falling column only writes its two ends, wrote " + w.writes);

        // A pile: sand is kept, slopes are at most 45 degrees, and it does not become one flat layer.
        w = new FakeWorld(-20, 0, -20, 40, 40, 40);
        w.fill(19, 0, 19, 3, 40, 3, SAND);
        sim = start(w);
        ticks = settle(w, sim, 2000);
        check(ticks >= 0, "a sand pile settles");
        check(w.count(SAND) == 360, "no sand is lost or made, have " + w.count(SAND));
        int steepest = 0;
        int top = 0;
        for (int x = -20; x < 19; x++) {
            for (int z = -20; z < 20; z++) {
                steepest = Math.max(steepest, Math.abs(height(w, x, z) - height(w, x + 1, z)));
                top = Math.max(top, height(w, x, z));
            }
        }
        check(steepest == 1, "sand piles at 45 degrees, steepest step " + steepest);
        check(top >= 5, "sand makes a heap, not a layer: " + top + " high");
        check(same(w, sim), "grid and world agree after settling");
        check(w.needlessWrites == 0, "only cells that differ from the world are noted, not " + w.needlessWrites + " others");
    }

    private static int height(FakeWorld w, int x, int z) {
        int h = 0;
        for (int y = w.y0; y < w.y0 + w.h; y++) {
            if (w.get(x, y, z) != AIR.id()) {
                h = y - w.y0 + 1;
            }
        }
        return h;
    }

    private static void liquids() {
        // Water falls every second tick.
        FakeWorld w = new FakeWorld(0, 0, 0, 1, 32, 1);
        w.set(0, 30, 0, WATER);
        MaterialSim sim = start(w);
        for (int t = 0; t < 10; t++) {
            tick(w, sim);
        }
        check(w.get(0, 25, 0) == WATER.id(), "water falls one block every second tick");

        // A column of water in a basin ends up level.
        w = new FakeWorld(-10, 0, -10, 20, 30, 20);
        w.fill(8, 0, 8, 4, 30, 4, WATER); // 480 cells: 1.2 layers of 400
        sim = start(w);
        int ticks = settle(w, sim, 4000);
        check(ticks >= 0, "water settles");
        check(w.amount(WATER) == 480, "no water is lost or made, have " + w.amount(WATER));
        int low = 99;
        int high = 0;
        for (int x = -10; x < 10; x++) {
            for (int z = -10; z < 10; z++) {
                low = Math.min(low, eighths(w, x, z));
                high = Math.max(high, eighths(w, x, z));
            }
        }
        check(low >= 8 && high <= 11 && high - low <= 2, "water levels out to a fifth of a block over the first layer, "
                + "between " + low + " and " + high + " eighths");
        check(same(w, sim), "grid and world agree about how full each cell is");

        // One block on flat ground becomes a puddle, and rests.
        w = new FakeWorld(0, 0, 0, 20, 8, 20);
        w.set(10, 0, 10, WATER);
        sim = start(w);
        ticks = settle(w, sim, 2000);
        check(ticks >= 0 && w.amount(WATER) == 1 && w.count(WATER) >= 5, "a block of water spreads to a puddle of "
                + w.count(WATER) + " cells");

        // Poured onto a part-filled cell it fills that up before anything lies on top.
        w = new FakeWorld(0, 0, 0, 1, 12, 1);
        w.put(0, 0, 0, Cells.of(BLOOD, 3));
        w.put(0, 4, 0, Cells.of(BLOOD, 4));
        w.put(0, 8, 0, Cells.of(BLOOD, 5));
        sim = start(w);
        settle(w, sim, 500);
        check(w.get(0, 0, 0) == BLOOD.id() && w.get(0, 1, 0) == Cells.of(BLOOD, 4) && w.get(0, 2, 0) == AIR.id(),
                "liquid tops up what is below it");

        // Through a low gap it only fills the other side as high as the gap: there is no pressure, as in Noita.
        w = new FakeWorld(0, 0, 0, 17, 12, 4);
        w.fill(8, 1, 0, 1, 11, 4, WALL);
        w.fill(0, 0, 0, 8, 10, 4, WATER);
        sim = start(w);
        ticks = settle(w, sim, 8000);
        check(ticks >= 0 && w.amount(WATER) == 320 && eighths(w, 12, 2) >= 7 && eighths(w, 12, 2) <= 9,
                "water runs through a gap, " + eighths(w, 4, 2) + " and " + eighths(w, 12, 2) + " eighths");

        for (Material m : Material.values()) {
            for (int a = 1; a <= Cells.FULL; a++) {
                byte c = Cells.of(m, a);
                check(Cells.material(c) == m && Cells.amount(c) == (m.kind() == Material.Kind.LIQUID ? a : Cells.FULL),
                        m + " " + a + "/8 survives a byte");
            }
        }
        check(Cells.of(WATER, 0) == AIR.id(), "nothing of something is air");

        // Sand sinks through water; water rises.
        w = new FakeWorld(0, 0, 0, 4, 20, 4);
        w.fill(0, 0, 0, 4, 6, 4, WATER);
        w.fill(0, 12, 0, 4, 2, 4, SAND);
        sim = start(w);
        ticks = settle(w, sim, 2000);
        check(ticks >= 0, "sand in water settles");
        // Two layers' worth, but a slope of 45 degrees may stand under water, so allow a third.
        int deep = 0;
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 4; z++) {
                for (int y = 0; y < 3; y++) {
                    deep += w.get(x, y, z) == SAND.id() ? 1 : 0;
                }
            }
        }
        check(deep == 32, "sand sinks to the bottom of water, " + deep + " of 32 did");
        check(layerIs(w, 7, WATER) && layerIs(w, 8, AIR), "water rises by what the sand takes up");

        // Oil under water swaps places with it, and both go to sleep.
        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 3, 6, OIL);
        w.fill(0, 3, 0, 6, 3, 6, WATER);
        sim = start(w);
        ticks = settle(w, sim, 4000);
        check(ticks >= 0, "oil and water settle");
        check(layerIs(w, 0, WATER) && layerIs(w, 2, WATER) && layerIs(w, 3, OIL) && layerIs(w, 5, OIL),
                "oil floats on water");

        // Side by side they end up layered too.
        w = new FakeWorld(0, 0, 0, 12, 12, 3);
        w.fill(0, 0, 0, 6, 4, 3, OIL);
        w.fill(6, 0, 0, 6, 4, 3, WATER);
        sim = start(w);
        ticks = settle(w, sim, 6000);
        check(ticks >= 0, "oil beside water settles");
        check(layerIs(w, 0, WATER) && layerIs(w, 3, OIL), "water runs under oil");
    }

    /** How high liquid stands in a column, in eighths of a block. */
    private static int eighths(FakeWorld w, int x, int z) {
        int n = 0;
        for (int y = w.y0; y < w.y0 + w.h; y++) {
            byte cell = w.get(x, y, z);
            n += Cells.material(cell).kind() == Material.Kind.LIQUID ? Cells.amount(cell) : 0;
        }
        return n;
    }

    private static void gasesAndFire() {
        FakeWorld w = new FakeWorld(0, 0, 0, 5, 40, 5);
        w.set(2, 0, 2, SMOKE);
        MaterialSim sim = start(w);
        int start = w.count(SMOKE);
        for (int t = 0; t < 8; t++) {
            tick(w, sim);
        }
        check(start == 1 && (w.count(SMOKE) == 0 || w.get(2, 2, 2) == SMOKE.id()), "smoke rises every fourth tick");
        w.fill(0, 0, 0, 5, 3, 5, SMOKE);
        w.wakeAll(sim);
        int ticks = settle(w, sim, 5000);
        check(ticks >= 0 && w.count(SMOKE) == 0, "smoke fades and then nothing is awake");

        w = new FakeWorld(0, 0, 0, 5, 12, 5);
        w.fill(0, 0, 0, 5, 4, 5, STEAM);
        sim = start(w);
        ticks = settle(w, sim, 5000);
        double water = w.amount(WATER);
        check(ticks >= 0 && w.count(STEAM) == 0 && water > 10 && water < 60,
                "about a third of the steam turns back into water, " + water + " of 100");

        // One flame burns a whole pool of oil, and then it is over.
        w = new FakeWorld(0, 0, 0, 12, 24, 12);
        w.fill(0, 0, 0, 12, 3, 12, OIL);
        w.set(0, 3, 0, FLAME);
        w.set(1, 3, 0, FLAME);
        w.set(0, 3, 1, FLAME);
        sim = start(w);
        ticks = settle(w, sim, 20000);
        check(ticks >= 0 && w.count(OIL) < 43, "fire burns at least nine tenths of a pool of oil, " + w.count(OIL) + " of 432 left");
        check(w.count(FLAME) == 0 && w.count(SMOKE) == 0, "fire burns out");

        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 2, 6, WATER);
        w.fill(0, 2, 0, 6, 1, 6, FLAME);
        sim = start(w);
        ticks = settle(w, sim, 5000);
        check(ticks >= 0 && w.count(FLAME) == 0 && w.amount(WATER) >= 72, "water puts fire out and is not used up");

        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 1, 6, SAND);
        w.fill(0, 1, 0, 6, 1, 6, FLAME);
        sim = start(w);
        settle(w, sim, 5000);
        check(w.count(SAND) == 36, "sand does not burn");
    }

    private static void lava() {
        FakeWorld w = new FakeWorld(0, 0, 0, 1, 32, 1);
        w.set(0, 30, 0, LAVA);
        MaterialSim sim = start(w);
        for (int t = 0; t < 16; t++) {
            tick(w, sim);
        }
        check(w.get(0, 26, 0) == LAVA.id(), "molten rock falls one block every fourth tick");

        w = new FakeWorld(0, 0, 0, 8, 16, 8);
        w.fill(0, 0, 0, 8, 2, 8, WATER); // 128
        w.fill(0, 8, 0, 8, 1, 8, LAVA); // 64
        sim = start(w);
        int ticks = settle(w, sim, 10000);
        check(ticks >= 0 && w.count(LAVA) == 0, "all molten rock over water cools, " + w.count(LAVA) + " left");
        check(w.count(ROCK) == 64, "each cell of molten rock becomes one of rock, " + w.count(ROCK));
        check(w.amount(WATER) < 128 && w.amount(WATER) >= 60, "each uses up at most one cell of water, "
                + w.amount(WATER) + " of 128 left");

        w = new FakeWorld(0, 0, 0, 6, 16, 6);
        w.fill(0, 0, 0, 6, 1, 6, OIL);
        w.set(0, 1, 0, LAVA);
        sim = start(w);
        ticks = settle(w, sim, 10000);
        check(ticks >= 0 && w.count(OIL) < 36 && w.amount(LAVA) == 1, "molten rock sets oil alight, " + w.count(OIL) + " of 36 left, lava " + w.amount(LAVA));
    }

    private static void acid() {
        // On earth: it digs, leaves fumes, and is gone in the end.
        FakeWorld w = new FakeWorld(0, 0, 0, 12, 24, 12);
        w.fill(0, 0, 0, 12, 12, 12, EARTH);
        w.fill(4, 12, 4, 4, 2, 4, ACID); // 32
        MaterialSim sim = start(w);
        boolean fumes = false;
        for (int t = 0; t < 400; t++) {
            tick(w, sim);
            fumes |= w.count(FUMES) > 0;
        }
        check(fumes, "acid gives off fumes while it eats");
        int ticks = settle(w, sim, 60000);
        int eaten = 12 * 12 * 12 - w.count(EARTH);
        check(ticks >= 0 && w.count(ACID) == 0 && w.count(FUMES) == 0, "acid is used up in the end, after " + ticks
                + ", left " + w.count(ACID) + " and " + w.count(FUMES) + " fumes");
        check(eaten > 32 * 3 && eaten < 32 * 9, "a block of acid eats several blocks of earth, ate " + eaten + " with 32");
        check(same(w, sim), "grid and world agree after acid");

        // It leaves walls (glass and the like), oil and molten rock alone.
        w = new FakeWorld(0, 0, 0, 6, 8, 6);
        w.fill(0, 0, 0, 6, 1, 6, WALL);
        w.fill(0, 1, 0, 6, 1, 6, ACID);
        sim = start(w);
        settle(w, sim, 60000);
        check(w.count(ACID) == 0 && layerIs(w, 0, WALL), "acid can't eat a wall");
        for (Material safe : new Material[]{OIL, LAVA, WALL, FLAME}) {
            check(Reaction.of(ACID.id(), safe.id()) == null, "acid leaves " + safe + " alone");
        }
        for (Material food : new Material[]{WATER, BLOOD, SLUDGE, SLIME, Material.VENOM, Material.COAL, Material.SNOW, SAND, GUNPOWDER, ROCK, TAINTED_ROCK, EARTH}) {
            check(Reaction.of(ACID.id(), food.id()) != null, "acid eats " + food);
        }

        // Sealed in glass with no air it keeps, and rests.
        w = new FakeWorld(0, 0, 0, 3, 3, 3);
        w.fill(0, 0, 0, 3, 3, 3, ACID);
        sim = start(w);
        check(settle(w, sim, 200) >= 0 && w.count(ACID) == 27, "sealed acid keeps");

        // Its fumes burn.
        w = new FakeWorld(0, 0, 0, 6, 6, 6);
        w.fill(0, 0, 0, 6, 6, 6, FUMES);
        w.set(3, 0, 3, FLAME);
        sim = start(w);
        int flames = 0;
        for (int t = 0; t < 20; t++) {
            tick(w, sim);
            flames = Math.max(flames, w.count(FLAME));
        }
        check(flames > 20, "a spark sets fumes alight, at most " + flames + " flames");
    }

    private static void blackPowder() {
        FakeWorld w = new FakeWorld(0, 0, 0, 10, 24, 10);
        w.fill(0, 0, 0, 10, 4, 10, EARTH); // 400
        w.fill(2, 4, 2, 6, 3, 6, GUNPOWDER); // 108
        MaterialSim sim = start(w);
        settle(w, sim, 1000);
        check(w.count(GUNPOWDER) == 108 && sim.blastCount() == 0, "black powder is harmless without fire");
        sim.place(4, 12, 4, FLAME.id());
        w.sync(sim);
        w.set(4, 7, 4, FLAME);
        w.wakeAll(sim);
        int blasts = 0;
        int most = 0;
        int burnt = 0;
        for (int t = 0; t < 200; t++) {
            tick(w, sim);
            if (w.count(GUNPOWDER) > 2) {
                burnt = t + 1;
            }
            blasts += sim.blastCount();
            most = Math.max(most, sim.blastCount());
            sim.clearBlasts();
        }
        check(w.count(GUNPOWDER) <= 2, "a heap goes off but for a grain that rolled away, left " + w.count(GUNPOWDER));
        check(burnt < 60, "and quickly, took " + burnt + " ticks");
        check(blasts > 60 && blasts <= 108 && most <= MaterialSim.MAX_BLASTS, "each cell is a blast, " + blasts);
        int cracked = 400 - w.count(EARTH);
        check(cracked > 2 && cracked < 60, "it cracks some of the ground, " + cracked);
        check(settle(w, sim, 5000) >= 0 && same(w, sim), "it settles after the blast");

        // A trail one block wide burns from end to end.
        w = new FakeWorld(0, 0, 0, 60, 6, 3);
        w.fill(0, 0, 1, 60, 1, 1, GUNPOWDER);
        w.set(0, 1, 1, FLAME);
        sim = start(w);
        check(settle(w, sim, 5000) >= 0 && w.count(GUNPOWDER) == 0, "a trail burns to its end, left " + w.count(GUNPOWDER));

        // Falls and piles like sand, and sinks in water.
        w = new FakeWorld(0, 0, 0, 1, 16, 1);
        w.fill(0, 0, 0, 1, 4, 1, WATER);
        w.set(0, 8, 0, GUNPOWDER);
        sim = start(w);
        settle(w, sim, 500);
        check(w.get(0, 0, 0) == GUNPOWDER.id() && w.count(WATER) == 4, "black powder sinks in water");
    }

    private static void sludgeBloodAndSlime() {
        // Order by weight: slime, blood, sludge, oil.
        FakeWorld w = new FakeWorld(0, 0, 0, 1, 16, 1);
        w.set(0, 0, 0, OIL);
        w.set(0, 1, 0, SLUDGE);
        w.set(0, 2, 0, BLOOD);
        w.set(0, 3, 0, SLIME);
        MaterialSim sim = start(w);
        settle(w, sim, 500);
        check(w.get(0, 0, 0) == SLIME.id() && w.get(0, 1, 0) == BLOOD.id() && w.get(0, 2, 0) == SLUDGE.id()
                && w.get(0, 3, 0) == OIL.id(), "liquids settle by weight");

        w = new FakeWorld(0, 0, 0, 8, 8, 8);
        w.fill(0, 0, 0, 8, 1, 8, SLUDGE);
        w.fill(0, 1, 0, 8, 2, 8, WATER);
        sim = start(w);
        int ticks = settle(w, sim, 60000);
        check(ticks > 40 && w.count(SLUDGE) == 0 && w.amount(WATER) == 192, "water slowly turns sludge into water, " + ticks);

        w = new FakeWorld(0, 0, 0, 8, 8, 8);
        w.fill(0, 0, 0, 8, 1, 8, SLIME);
        w.fill(0, 1, 0, 8, 1, 8, WATER);
        sim = start(w);
        ticks = settle(w, sim, 60000);
        check(ticks > 40 && w.count(SLIME) == 0 && w.amount(WATER) == 64, "water slowly washes slime away, " + ticks);

        // Fire: put out by slime (which goes with it), blood and sludge.
        for (Material wet : new Material[]{SLIME, BLOOD, SLUDGE}) {
            w = new FakeWorld(0, 0, 0, 1, 2, 1);
            w.set(0, 0, 0, wet);
            w.set(0, 1, 0, FLAME);
            sim = start(w);
            for (int t = 0; t < 4; t++) {
                tick(w, sim);
            }
            check(w.count(FLAME) == 0 && w.count(wet) == (wet == SLIME ? 0 : 1), wet + " puts out fire");
        }

        // Molten rock.
        check(meltsWith(BLOOD, ROCK) && meltsWith(SLIME, ROCK), "blood and slime cool molten rock to rock");
        check(meltsWith(SLUDGE, TAINTED_ROCK), "sludge cools molten rock to tainted rock");
        w = new FakeWorld(0, 0, 0, 4, 12, 4);
        w.fill(0, 0, 0, 4, 2, 4, LAVA); // 32
        w.fill(0, 4, 0, 4, 1, 4, SAND);
        sim = start(w);
        settle(w, sim, 20000);
        check(w.count(SAND) == 0 && Math.abs(w.amount(LAVA) - 32) < 6, "molten rock melts sand and hardly grows, " + w.amount(LAVA));

        // Films: as much comes of them as of the full blocks they were, give or take the dice.
        w = new FakeWorld(0, 0, 0, 32, 6, 32);
        w.fill(0, 0, 0, 32, 2, 32, WATER);
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                w.put(x, 4, z, Cells.of(LAVA, 1)); // 128 blocks
            }
        }
        sim = start(w);
        settle(w, sim, 5000);
        check(w.count(LAVA) == 0 && w.count(ROCK) > 80 && w.count(ROCK) < 180, "a film of molten rock leaves only as "
                + "much rock as it was, " + w.count(ROCK) + " of 128");
        w = new FakeWorld(0, 0, 0, 24, 12, 24);
        w.fill(0, 0, 0, 24, 8, 24, EARTH);
        w.fill(0, 8, 0, 24, 1, 6, ACID); // 144, which spreads thin
        sim = start(w);
        settle(w, sim, 60000);
        int eaten = 24 * 24 * 8 - w.count(EARTH);
        check(w.count(ACID) == 0 && eaten > 144 * 3 && eaten < 144 * 9, "nor does thin acid eat more, " + eaten + " with 144");
    }

    /** A map from text: one string a layer row, from the bottom up; '#' is solid, '?' is away, all else is free. */
    private static Basin.Space map(String[]... layers) {
        return (x, y, z) -> {
            if (y < 0) {
                return Basin.Cell.SOLID;
            }
            if (y >= layers.length || z < 0 || z >= layers[y].length || x < 0 || x >= layers[y][z].length()) {
                return Basin.Cell.FREE;
            }
            char c = layers[y][z].charAt(x);
            return c == '#' ? Basin.Cell.SOLID : c == '?' ? Basin.Cell.AWAY : Basin.Cell.FREE;
        };
    }

    private static void pools() {
        String[] small = {"######", "#..###", "######", "######"};
        String[] wide = {"######", "#....#", "#....#", "######"};
        Basin.Space hollow = map(small, wide, wide);
        check(Basin.fill(hollow, 4, 6, 2, 100, 14).size() == 2 + 8 + 8,
                "poured out next to the deepest spot, it runs there and fills up to the rim");
        java.util.List<int[]> some = Basin.fill(hollow, 1, 2, 1, 11, 14);
        check(some.size() == 18 && some.get(9)[3] == 8 && some.get(10)[3] == 1 && some.get(17)[3] == 1,
                "what isn't enough for a layer makes a shallow one");
        some = Basin.fill(hollow, 1, 2, 1, 1, 14);
        check(some.size() == 2 && some.get(0)[3] == 4, "one block in a hollow of two is half deep");
        check(Basin.fill(hollow, 1, 2, 1, 0, 14).isEmpty(), "nothing is nothing");
        int[] first = Basin.fill(hollow, 4, 6, 2, 100, 14).get(0);
        check(first[1] == 0, "from the bottom up");
        check(Basin.fill(map(wide), 2, 5, 2, 100, 14).size() == 8, "it doesn't stand above the rim");
        check(Basin.fill(map(), 0, 3, 0, 1000, 5).isEmpty(), "nothing stays on open ground");
        check(Basin.fill(map(new String[]{"####", "#..?", "####"}), 1, 0, 1, 100, 14).isEmpty(),
                "a hollow that goes on where we can't write is left alone");
        check(Basin.fill(hollow, 0, 0, 0, 100, 14).isEmpty(), "nothing in solid rock");
        check(Basin.fill((x, y, z) -> Basin.Cell.FREE, 0, 0, 0, 100, 14).isEmpty(), "nor over a bottomless pit");
    }

    private static void flasks() {
        java.util.Random random = new java.util.Random(5);
        Flask f = Flask.of(WATER, 30).with(OIL, 10);
        check(f.amount() == 40 && f.room() == 40 && f.most() == WATER && !f.isEmpty(), "a flask holds a mix");
        check(f.with(BLOOD, 100).amount() == Flask.CAPACITY && f.with(BLOOD, 100).amount(BLOOD) == 40, "up to its brim");
        check(f.with(WATER, -30).with(OIL, -99).equals(Flask.EMPTY) && Flask.EMPTY.next(random::nextInt) == null, "and runs out");
        check(new Flask(java.util.Map.of(SAND, 20)).isEmpty(), "only liquids go in");
        int oil = 0;
        for (int i = 0; i < 4000; i++) {
            oil += f.next(random::nextInt) == OIL ? 1 : 0;
        }
        check(oil > 800 && oil < 1200, "a quarter oil comes out as a quarter oil, " + oil + " of 4000");
        Flask still = f;
        for (int i = 0; i < 200; i++) {
            still = still.react(random::nextInt);
        }
        check(still.equals(f), "oil and water don't react");
        Flask sludge = Flask.of(WATER, 20).with(SLUDGE, 20);
        Flask melt = Flask.of(LAVA, 20).with(WATER, 20);
        for (int i = 0; i < 4000; i++) {
            sludge = sludge.react(random::nextInt);
            melt = melt.react(random::nextInt);
        }
        check(sludge.equals(Flask.of(WATER, 40)), "water cleans sludge in a flask too, " + sludge);
        check(melt.isEmpty(), "molten rock and water leave nothing, " + melt);

        Stomach s = new Stomach();
        double over = 0;
        for (int i = 0; i < 7; i++) {
            over += s.swallow(WATER, Flask.CAPACITY);
        }
        check(over == 0 && s.fullness() > 0.9 && s.fullness() < 1, "seven flasks fit, " + s.fullness());
        check(s.swallow(WATER, Flask.CAPACITY) == 40 && s.fullness() == 1, "the eighth is half too much");
        check(s.swallow(WATER, 5) == 5, "and then all is");
        s.pass(5);
        check(s.fullness() == 1, "it stays a while");
        s.pass(105);
        check(Math.abs(s.fullness() - 5.0 / 6) < 1e-9, "then it goes, " + s.fullness());
        check(s.left(Stomach.Effect.POISONED) == 0, "water does nothing");
        s.swallow(Material.SPIRITS, 10);
        s.swallow(Material.VENOM, 10);
        check(s.left(Stomach.Effect.DRUNK) == 30 && s.left(Stomach.Effect.POISONED) == 12, "spirits and venom do");
        check(Stomach.load(s.save()).save().equals(s.save()) && Stomach.load(java.util.List.of()).isEmpty(), "saving keeps it");
        s.swallow(ACID, 80);
        check(s.left(Stomach.Effect.POISONED) == Stomach.LONGEST, "nothing lasts for ever");
        s.pass(10_000);
        check(s.isEmpty(), "in the end it is empty");
        s.swallow(Material.SLIME, 10, false);
        check(s.fullness() == 0 && s.left(Stomach.Effect.SICK) == 15, "what doesn't fill still has its effects");
        s.cure(Stomach.Effect.SICK);
        check(s.isEmpty(), "cured");
        s.fillTo(0.5);
        s.pass(5, 2.0);
        s.pass(10, 2.0);
        check(Math.abs(s.fullness() * Stomach.CAPACITY - (Stomach.CAPACITY / 2.0 - 20)) < 1e-9, "hungry twice as fast");
    }

    /** Covered in everything that isn't magic. */
    private static Stains drenched() {
        Stains s = new Stains();
        for (Stain stain : Stain.values()) {
            s.splash(stain, stain.from().isMagic() ? 0.0 : 1.0);
        }
        return s;
    }

    /** Magic liquids: what they do to who wears or drinks them, and to each other. */
    private static void magic() {
        Stains s = new Stains();
        for (Stain stain : Stain.values()) {
            s.splash(stain, (stain.ordinal() + 1) / 20.0);
        }
        Stains back = Stains.unpack(s.pack());
        boolean kept = true;
        for (Stain stain : Stain.values()) {
            kept &= Math.abs(back.cover(stain) - s.cover(stain)) < 0.002;
        }
        check(kept && back.pack().equals(s.pack()), "packing keeps every stain");
        int all = 0;
        for (Material m : Material.values()) {
            if (m.isMagic()) {
                check(Stain.of(m) != null && Stain.of(m).powers() != 0 && Reaction.of(ACID.id(), m.id()) == null,
                        m + " leaves a stain with a power, and acid leaves it alone");
                all |= Stain.of(m).powers();
            }
        }
        check(all == (1 << Power.values().length) - 1, "there is a liquid for every power");

        s.clear();
        s.splash(Stain.VEILED, 1.0);
        check(Power.of(s) == Power.VEIL.bit(), "a veil hides");
        s.splash(Stain.BLOODIED, 0.1);
        check(Power.VEIL.in(Power.of(s)), "a speck on it does nothing");
        s.splash(Stain.BLOODIED, 0.2);
        check(!Power.VEIL.in(Power.of(s)), "blood on it shows");
        s.clear();
        s.splash(Stain.GALEBORNE, 0.5);
        check(Power.of(s) == (Power.HASTE.bit() | Power.LIFT.bit()), "gale gives both");
        check(Power.damage(10, Power.RAGE.bit(), 0) == 20 && Power.damage(10, 0, Power.WEAK.bit()) == 15
                && Power.damage(10, Power.RAGE.bit(), Power.WARD.bit() | Power.WEAK.bit()) == 0 && Power.damage(10, 0, 0) == 10,
                "rage deals more, weakness takes more, a ward takes nothing");

        s.clear();
        s.splash(Stain.CHARMED, 1.0);
        s.splash(Stain.WARDED, 1.0);
        s.splash(Stain.ENRAGED, 1.0);
        s.dry(5, true, 1);
        check(s.has(Stain.CHARMED) && !s.has(Stain.WARDED) && s.has(Stain.ENRAGED), "a ward runs off soon, rage later");
        s.dry(1000, true, 1);
        s.heat(1000);
        check(s.has(Stain.CHARMED) && !s.has(Stain.ENRAGED), "a charm doesn't, not even in fire");
        s.soak(Stain.SOAKED, 1.0, 1.0);
        check(!s.has(Stain.CHARMED), "it washes off");

        Stomach stomach = new Stomach();
        stomach.swallow(Material.HASTE, 10);
        stomach.swallow(Material.WARD, 5);
        check(stomach.powers() == Power.HASTE.bit() && stomach.left(Stomach.Effect.SICK) > 0,
                "drinking speeds you up; a ward in the stomach only makes sick");
        stomach.pass(13);
        check(stomach.powers() == 0, "for a while");
        check(Stomach.load(java.util.List.of(8.0, 1.0, 5.0, 0.0, 2.0, 0.0)).left(Stomach.Effect.DRUNK) == 2.0,
                "a stomach saved before there was magic still loads");

        check(mixes(Material.MUDDLE, Material.RAGE, Material.CHARM) > 60, "muddle and rage make charm");
        check(mixes(Material.HASTE, Material.LIFT, Material.GALE) > 60, "haste and lift make gale, "
                + mixes(Material.HASTE, Material.LIFT, Material.GALE));
        check(mixes(Material.VEIL, WATER, WATER) > 95, "water spoils a veil");
        check(mixes(Material.MANA, WATER, Material.MANA) > 95, "mana takes over water");
        check(mixes(Material.WEAK, Material.RAGE, Material.WEAK) > 45 && mixes(Material.WEAK, Material.RAGE, Material.RAGE) < 5,
                "weakness spoils rage");
        for (Material m : new Material[]{Material.VEIL, Material.MANA, Material.RAGE, BLOOD, ACID}) {
            FakeWorld w = new FakeWorld(0, 0, 0, 6, 6, 6);
            w.fill(0, 0, 0, 6, 1, 6, m);
            w.fill(1, 4, 1, 4, 1, 4, Material.PURE);
            MaterialSim sim = start(w);
            for (int t = 0; t < 1500; t++) {
                tick(w, sim);
            }
            check(w.amount(m) < 10 && w.count(Material.PURE) == 16, "cleansing salt turns " + m + " to water and stays, "
                    + w.amount(m) + " and " + w.count(Material.PURE));
        }
        check(Reaction.of(Material.MEND.id(), Material.PURE.id()).activeTo() == GUNPOWDER, "it goes bad on what heals");
        check(meltsWith(Material.MANA, Material.ROCK), "magic cools molten rock as water does");

        // Noita's odds for what one finds.
        java.util.Random dice = new java.util.Random(5);
        java.util.EnumMap<Material, Integer> found = new java.util.EnumMap<>(Material.class);
        int magic = 0;
        for (int i = 0; i < 200_000; i++) {
            Material m = Flask.found(dice::nextInt);
            found.merge(m, 1, Integer::sum);
            magic += m.isMagic() ? 1 : 0;
        }
        check(Math.abs(magic / 200_000.0 - 0.75) < 0.01 && found.get(Material.RAGE) > 15_000 && found.get(WATER) > 5_000,
                "three flasks in four are magic");
        check(found.get(Material.MEND) < 200 && found.get(Material.WEAK) < 900 && !found.containsKey(Material.GALE),
                "healing almost never, " + found.get(Material.MEND) + " in 200,000");
        int pouches = 0;
        for (int i = 0; i < 140_000; i++) {
            pouches += Flask.foundPouch(dice::nextInt) ? 1 : 0;
        }
        check(Math.abs(pouches - 10_000) < 500, "one in fourteen is a pouch, " + pouches);
        Flask pouch = Flask.of(Flask.foundPowder(dice::nextInt), 1000);
        check(pouch.pouch() && pouch.amount() == Flask.POUCH_CAPACITY && pouch.with(WATER, 8).equals(pouch)
                && !Flask.EMPTY.takes(SAND) && Flask.EMPTY_POUCH.takes(SAND), "a pouch holds fifteen blocks of powder, no liquid");
    }

    /** Percent of a mixed pool that is {@code into} after a minute. */
    private static int mixes(Material a, Material b, Material into) {
        FakeWorld w = new FakeWorld(0, 0, 0, 8, 6, 8);
        w.fill(0, 0, 0, 4, 2, 8, a);
        w.fill(4, 0, 0, 4, 2, 8, b);
        MaterialSim sim = start(w);
        for (int t = 0; t < 2400; t++) {
            tick(w, sim);
        }
        return (int) (w.amount(into) * 100 / 128);
    }

    private static void stains() {
        Stains s = new Stains();
        check(!s.any() && !s.stopsFire() && s.pack().isEmpty() && s.isClean(), "clean to begin with");
        for (int i = 0; i < 4; i++) {
            s.soak(Stain.BLIGHTED, 0.5, 0.25);
        }
        check(s.has(Stain.BLIGHTED) && Math.abs(s.cover(Stain.BLIGHTED) - 0.75) < 1e-9,
                "a second up to the hips covers three quarters, " + s.cover(Stain.BLIGHTED));
        s.soak(Stain.BLIGHTED, 0.1, 5);
        check(s.cover(Stain.BLIGHTED) == 0.75, "shallow sludge doesn't take any off");
        check(Stains.unpack(s.pack()).pack().equals(s.pack())
                && Math.abs(Stains.unpack(s.pack()).cover(Stain.BLIGHTED) - 0.75) < 0.002, "packing keeps it");
        s.soak(Stain.SOAKED, 0.5, 1.0);
        check(!s.has(Stain.BLIGHTED) && s.has(Stain.SOAKED), "water washes sludge off");

        s.clear();
        s.splash(Stain.OILY, 1.0);
        check(!s.stopsFire() && s.any(), "oil doesn't stop fire");
        s.heat(10);
        check(s.cover(Stain.OILY) == 1.0, "fire doesn't dry oil");
        s.burnOff(3);
        check(Math.abs(s.cover(Stain.OILY) - 0.5) < 1e-9, "it burns off");

        for (Stain wet : new Stain[]{Stain.SOAKED, Stain.BLOODIED, Stain.OOZY, Stain.BLIGHTED}) {
            s.clear();
            s.splash(wet, 0.1);
            boolean tooThin = !s.stopsFire() && !s.any();
            s.splash(wet, 0.9);
            check(tooThin && s.stopsFire(), wet + " stops fire once there is enough of it");
        }
        s.heat(2);
        check(s.stopsFire(), "for a while");
        s.heat(1);
        check(!s.any(), "until the fire has dried it off");

        Stains still = drenched();
        Stains moving = drenched();
        Stains quick = drenched();
        still.dry(10, false, 1);
        moving.dry(10, true, 1);
        quick.dry(10, true, 2);
        check(still.cover(Stain.OOZY) > 0.7 && moving.cover(Stain.OOZY) < 0.4 && moving.any() && !quick.any(),
                "stains drop off faster on the move, and faster still with a perk");
        // Many small steps through the packed form, as the game does it, lose nothing noticeable.
        Stains steps = drenched();
        for (int i = 0; i < 40; i++) {
            steps = Stains.unpack(steps.pack());
            steps.dry(0.25, false, 1);
        }
        check(Math.abs(steps.cover(Stain.OOZY) - still.cover(Stain.OOZY)) < 0.02, "small steps add up, "
                + steps.cover(Stain.OOZY) + " and " + still.cover(Stain.OOZY));

        check(Contact.perSecond(ACID) > Contact.perSecond(LAVA) && Contact.perSecond(LAVA) > Contact.perSecond(Material.TOXIC_GAS)
                && Contact.perSecond(WATER) == 0, "acid is worst, then molten rock, then gas");
        check(Contact.perSecond(ACID, 0.01) == 0 && Contact.perSecond(ACID, 0.5) == Contact.perSecond(ACID, 1),
                "a drop does nothing, half in is as bad as all in");
    }

    /** Spirits, venom, coal and snow. */
    private static void firstLayers() {
        FakeWorld w = new FakeWorld(0, 0, 0, 10, 20, 10);
        w.fill(0, 0, 0, 10, 2, 10, Material.SPIRITS);
        w.fill(4, 2, 4, 2, 1, 2, FLAME);
        MaterialSim sim = start(w);
        int spirits = settle(w, sim, 20000);
        check(w.amount(Material.SPIRITS) < 40, "spirits burn off, " + w.amount(Material.SPIRITS) + " of 200 left");
        w = new FakeWorld(0, 0, 0, 10, 20, 10);
        w.fill(0, 0, 0, 10, 2, 10, Material.COAL);
        w.fill(3, 2, 3, 4, 1, 4, FLAME);
        sim = start(w);
        int coal = settle(w, sim, 40000);
        check(coal > spirits && w.count(Material.COAL) < 40, "coal burns slowly, " + coal + " ticks and " + spirits
                + " for spirits, " + w.count(Material.COAL) + " of 200 left");

        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 2, 6, WATER);
        w.fill(0, 5, 0, 6, 1, 6, Material.SNOW);
        sim = start(w);
        settle(w, sim, 2000);
        check(layerIs(w, 1, WATER) && layerIs(w, 2, Material.SNOW), "snow lies on water");
        w.fill(0, 3, 0, 6, 1, 6, FLAME);
        w.wakeAll(sim);
        settle(w, sim, 5000);
        check(w.count(FLAME) == 0 && w.count(Material.SNOW) < 36 && w.count(Material.SNOW) + w.amount(WATER) == 108,
                "fire melts it to water and goes out, " + w.count(Material.SNOW) + " left");

        check(meltsWith(Material.VENOM, TAINTED_ROCK), "venom cools molten rock to tainted rock");
        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 1, 6, BLOOD);
        w.fill(0, 1, 0, 6, 1, 6, Material.VENOM);
        sim = start(w);
        settle(w, sim, 60000);
        check(w.amount(SLIME) > 20 && w.amount(BLOOD) < 12, "venom turns blood to slime, "
                + w.amount(SLIME));
        w = new FakeWorld(0, 0, 0, 6, 12, 6);
        w.fill(0, 0, 0, 6, 1, 6, SLIME);
        w.fill(0, 1, 0, 6, 1, 6, Material.SPIRITS);
        sim = start(w);
        settle(w, sim, 60000);
        check(w.count(SLIME) == 0 && w.amount(Material.SPIRITS) == 36, "spirits dissolve slime");
    }

    private static boolean meltsWith(Material wet, Material to) {
        FakeWorld w = new FakeWorld(0, 0, 0, 1, 8, 1);
        w.set(0, 0, 0, wet);
        w.set(0, 1, 0, LAVA);
        MaterialSim sim = start(w);
        settle(w, sim, 1000);
        return w.count(LAVA) == 0 && w.count(to) >= 1;
    }

    private static void sleepingAndWaking() {
        FakeWorld w = new FakeWorld(-16, 0, -16, 32, 32, 32);
        w.fill(0, 0, 0, 32, 1, 32, WALL);
        w.fill(4, 1, 4, 24, 6, 24, SAND);
        MaterialSim sim = start(w);
        settle(w, sim, 2000);
        TickBudget b = new TickBudget(() -> 0L, 1L, 1_000_000, 1_000_000);
        sim.tick(b, MaterialSim.Area.EVERYWHERE);
        check(b.cells() == 0 && sim.awakeSections() == 0, "settled sand costs nothing");

        // Digging out the block under the pile wakes only what is near.
        w.set(0, 0, 0, AIR);
        sim.worldChanged(0, 0, 0, AIR.id());
        b = new TickBudget(() -> 0L, 1L, 1_000_000, 1_000_000);
        sim.tick(b, MaterialSim.Area.EVERYWHERE);
        w.sync(sim);
        check(b.cells() > 0 && b.cells() <= 27, "a change wakes only the cells next to it, " + b.cells());
        settle(w, sim, 2000);
        check(w.get(0, 0, 0) == SAND.id() && w.count(SAND) == 24 * 24 * 6, "sand fills a hole dug under it");

        // A player puts a block into the grid: it is there for the simulation too, and is not written back.
        int before = w.writes;
        w.set(5, 20, 5, SAND);
        sim.worldChanged(5, 20, 5, SAND.id());
        check(sim.changedSections().isEmpty() && w.writes == before, "a change the world made is not written back");
        settle(w, sim, 2000);
        check(w.get(5, 20, 5) == AIR.id() && w.count(SAND) == 24 * 24 * 6 + 1, "a placed block falls");

        // Sections nobody needs are dropped, and come back from the world when something happens there.
        for (int t = 0; t < 900; t++) {
            tick(w, sim);
        }
        check(sim.trackedSections() == 0, "settled sections are dropped, " + sim.trackedSections() + " left");
        w.set(-3, 0, -3, AIR);
        sim.worldChanged(-3, 0, -3, AIR.id());
        settle(w, sim, 2000);
        check(w.get(-3, 0, -3) == SAND.id() && same(w, sim), "a dropped section wakes up again");
    }

    private static FakeWorld room(TestBox kind, int w, int h, int d) {
        FakeWorld world = new FakeWorld(-w / 2, -h / 2, 3, w, h, d);
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
                    world.fill(x, y, z, 1, 1, 1, kind.cell(x, y, z, w, h, d));
                }
            }
        }
        return world;
    }

    private static void crossingSections() {
        // Gas rising into a section that is awake already and updated later in the same step must stay awake.
        FakeWorld w = new FakeWorld(0, 0, 0, 16, 64, 16);
        w.fill(0, 8, 0, 16, 16, 16, STEAM);
        MaterialSim sim = start(w);
        check(settle(w, sim, 20000) >= 0 && w.count(STEAM) == 0, "no steam hangs in the air for good, "
                + w.count(STEAM) + " left");
        w = new FakeWorld(-16, 0, -16, 32, 48, 32);
        w.fill(0, 1, 0, 32, 1, 32, SMOKE);
        w.fill(4, 12, 4, 24, 8, 24, FUMES);
        sim = start(w);
        check(settle(w, sim, 20000) >= 0 && w.count(FUMES) + w.count(SMOKE) == 0, "nor smoke or fumes, "
                + w.count(FUMES) + " and " + w.count(SMOKE) + " left");

        // Gas that leaves the simulated area is gone. Sand that does so waits there.
        w = new FakeWorld(0, 0, 0, 16, 64, 16);
        w.fill(0, 28, 0, 16, 1, 16, SMOKE);
        w.set(5, 40, 5, SAND);
        sim = start(w);
        for (int t = 0; t < 40; t++) {
            sim.tick(TickBudget.unlimited(), (sx, sy, sz) -> sy < 2);
            w.sync(sim);
        }
        boolean above = false;
        for (int y = 32; y < 64; y++) {
            above |= !layerIs(w, y, AIR) && y != 40;
        }
        check(!above && w.count(SMOKE) < 20 && w.get(5, 40, 5) == SAND.id(), "gas doesn't pile up outside the area");
    }

    private static void budgets() {
        // The write cap holds every tick, and what falls is the same in the end, only later.
        FakeWorld w = room(TestBox.SAND, 32, 32, 16);
        int sand = w.count(SAND);
        MaterialSim sim = start(w);
        int cap = 500;
        int worst = 0;
        int ticks = 0;
        while (!sim.asleep() && ticks < 20000) {
            sim.tick(new TickBudget(() -> 0L, 1L, Integer.MAX_VALUE, cap), MaterialSim.Area.EVERYWHERE);
            worst = Math.max(worst, w.sync(sim));
            ticks++;
        }
        check(worst > cap / 2 && worst <= cap + 32, "no tick writes more than the cap (and one row), worst " + worst);
        check(sim.asleep() && w.count(SAND) == sand, "a capped spill still settles with all its sand");
        check(sim.steps() < ticks, "a capped spill runs slower: " + sim.steps() + " steps in " + ticks + " ticks");
        check(same(w, sim), "grid and world agree after a capped spill");

        // Cell cap.
        w = room(TestBox.WATER, 32, 32, 16);
        sim = start(w);
        worst = 0;
        for (int t = 0; t < 300; t++) {
            TickBudget b = new TickBudget(() -> 0L, 1L, 1000, Integer.MAX_VALUE);
            sim.tick(b, MaterialSim.Area.EVERYWHERE);
            w.sync(sim);
            worst = Math.max(worst, b.cells());
        }
        check(worst >= 1000 && worst <= 1016, "no tick updates more cells than the cap (and one row), worst " + worst);

        // Time: a clock that jumps 10 us at every look, against 200 us a tick.
        long[] now = {0};
        w = room(TestBox.LAYERS, 32, 32, 16);
        double water = w.amount(WATER);
        sim = start(w);
        long longest = 0;
        ticks = 0;
        while (!sim.asleep() && ticks < 50000) {
            long from = now[0];
            sim.tick(new TickBudget(() -> now[0] += 10_000, 200_000, Integer.MAX_VALUE, Integer.MAX_VALUE),
                    MaterialSim.Area.EVERYWHERE);
            longest = Math.max(longest, now[0] - from);
            w.sync(sim);
            ticks++;
        }
        check(longest <= 230_000, "a tick stops when its time is up, longest " + longest / 1000 + " us");
        check(sim.asleep() && w.amount(WATER) == water, "a timed spill still settles with all its water");

        // At most one step starts per tick, however small the leftovers.
        w = room(TestBox.SAND, 24, 24, 16);
        sim = start(w);
        boolean one = true;
        for (int t = 0; t < 200; t++) {
            int from = sim.steps();
            sim.tick(new TickBudget(() -> 0L, 1L, Integer.MAX_VALUE, 900), MaterialSim.Area.EVERYWHERE);
            w.sync(sim);
            one &= sim.steps() - from <= 1;
        }
        check(one, "never more than one step starts per tick");

        AdaptiveScale scale = new AdaptiveScale();
        for (int t = 0; t < 10; t++) {
            scale.update(48);
        }
        double low = scale.scale();
        check(low < 0.3 && low >= AdaptiveScale.FLOOR, "the budget shrinks when ticks are slow, to " + low);
        scale.update(30);
        check(scale.scale() == low, "it holds in between");
        for (int t = 0; t < 60; t++) {
            scale.update(12);
        }
        check(scale.scale() == 1.0, "it grows back when ticks are fast again");
        for (int t = 0; t < 200; t++) {
            scale.update(200);
        }
        check(scale.scale() == AdaptiveScale.FLOOR, "it never shrinks to nothing");
    }

    private static void world() {
        // What is not loaded is solid; when it loads, things run on into it.
        FakeWorld w = new FakeWorld(0, 0, 0, 32, 8, 4);
        w.missing.add(MaterialSim.key(1, 0, 0));
        w.fill(0, 0, 0, 16, 3, 4, WATER);
        MaterialSim sim = start(w);
        int ticks = settle(w, sim, 2000);
        check(ticks >= 0 && w.get(16, 0, 0) == AIR.id(), "nothing runs into a part of the world that is not loaded");
        w.missing.clear();
        sim.loaded(1, 0, 0);
        settle(w, sim, 2000);
        check(Cells.material(w.get(24, 0, 1)) == WATER && w.amount(WATER) == 192, "water runs on when the next part loads");

        // Unloading drops the section and turns it solid again.
        w.missing.add(MaterialSim.key(1, 0, 0));
        sim.unload(1, 0, 0);
        w.set(15, 0, 0, SAND);
        sim.worldChanged(15, 0, 0, SAND.id());
        settle(w, sim, 2000);
        check(!sim.tracks(1, 0, 0) && sim.asleep(), "an unloaded section is let go");

        // Away from players nothing moves; it carries on when one comes near.
        w = new FakeWorld(0, 0, 0, 4, 48, 4);
        w.fill(0, 40, 0, 4, 2, 4, SAND);
        sim = start(w);
        for (int t = 0; t < 50; t++) {
            sim.tick(TickBudget.unlimited(), (sx, sy, sz) -> sy < 2);
            w.sync(sim);
        }
        check(w.writes == 0 && !sim.asleep(), "sections away from players wait");
        settle(w, sim, 2000);
        check(layerIs(w, 0, SAND) && layerIs(w, 1, SAND), "and carry on when a player comes near");

        // place() goes to the world, and the same seed gives the same run.
        long a = run(77);
        check(a == run(77), "the same seed gives the same result");
        check(a != run(78), "another seed gives another one");
    }

    private static long run(int seed) {
        FakeWorld w = new FakeWorld(0, 0, 0, 20, 20, 20);
        MaterialSim sim = new MaterialSim(w, seed);
        for (int i = 0; i < 300; i++) {
            sim.place(5 + i % 10, 5 + i / 50, 5 + i / 10 % 5, (i % 3 == 0 ? WATER : SAND).id());
        }
        w.sync(sim);
        settle(w, sim, 2000);
        long hash = 17;
        for (int i = 0; i < 8000; i++) {
            hash = hash * 31 + w.get(i % 20, i / 400, i / 20 % 20);
        }
        return hash;
    }

    private static void boxes() {
        for (TestBox kind : TestBox.values()) {
            FakeWorld w = room(kind, 24, 24, 16);
            int sand = w.count(SAND);
            MaterialSim sim = start(w);
            int ticks = settle(w, sim, 30000);
            check(ticks >= 0 && w.count(SAND) == sand && same(w, sim),
                    "the " + kind + " box settles, after " + ticks + " ticks");
        }
        FakeWorld w = room(TestBox.LAYERS, 24, 24, 16);
        MaterialSim sim = start(w);
        settle(w, sim, 30000);
        check(w.get(0, -12, 3) == SAND.id() && w.get(0, 0, 3) == AIR.id(), "layers end up with sand at the bottom");

        SimStats stats = new SimStats(SimStats.LONG);
        for (int i = 1; i <= 100; i++) {
            stats.add(new SimStats.Tick(i, 1, 10, 0, 0, 0, 0, 0, i % 2));
        }
        check(stats.simMs().avg() == 50.5 && stats.simMs().max() == 100 && stats.simMs().p95() == 96
                && stats.speed() == 0.5, "stats add up");
        for (int i = 0; i < 20000; i++) {
            stats.add(new SimStats.Tick(2, 1, 10, 0, 0, 0, 0, 0, 1));
        }
        check(stats.ticks() == 12000 && stats.simMs().max() == 2, "stats keep the last ten minutes");
    }

    private static boolean layerIs(FakeWorld w, int y, Material m) {
        for (int x = 0; x < w.w; x++) {
            for (int z = 0; z < w.d; z++) {
                if (w.get(w.x0 + x, w.y0 + y, w.z0 + z) != m.id()) {
                    return false;
                }
            }
        }
        return true;
    }
}
