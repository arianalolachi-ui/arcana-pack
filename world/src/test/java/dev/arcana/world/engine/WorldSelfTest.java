package dev.arcana.world.engine;

import dev.arcana.bestiary.engine.EnemyType;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/** Checks of the run layout, without Minecraft: {@code ./gradlew :world:worldSelfTest}. */
public final class WorldSelfTest {

    private static final int SEEDS = 40;
    private static int checks;
    private static int failures;

    private static synchronized void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + what);
        }
    }

    /** All blocks of a run, for walking around in. */
    private static final class Grid {
        private final byte[][] columns = new byte[Descent.WIDTH / 16 * Descent.DEPTH / 16][];

        Grid(RunPlan plan) {
            for (int cx = 0; cx < Descent.WIDTH / 16; cx++) {
                for (int cz = 0; cz < Descent.DEPTH / 16; cz++) {
                    columns[cx * (Descent.DEPTH / 16) + cz] = plan.column(cx, cz);
                }
            }
        }

        Mat at(int x, int y, int z) {
            if (x < 0 || z < 0 || x >= Descent.WIDTH || z >= Descent.DEPTH || y < Descent.MIN_Y || y >= Descent.MAX_Y) {
                return Mat.DENSE;
            }
            return RunPlan.read(columns[(x >> 4) * (Descent.DEPTH / 16) + (z >> 4)], x & 15, y, z & 15);
        }

        boolean fits(int x, int y, int z) {
            return at(x, y, z) == Mat.AIR && at(x, y + 1, z) == Mat.AIR;
        }

        /** Everywhere a flying player two blocks tall gets to. */
        boolean[] reach(int x, int y, int z) {
            boolean[] seen = new boolean[Descent.WIDTH * Descent.DEPTH * Descent.HEIGHT];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            if (fits(x, y, z)) {
                seen[id(x, y, z)] = true;
                queue.add(new int[]{x, y, z});
            }
            int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            while (!queue.isEmpty()) {
                int[] p = queue.poll();
                for (int[] s : steps) {
                    int nx = p[0] + s[0];
                    int ny = p[1] + s[1];
                    int nz = p[2] + s[2];
                    if (ny < Descent.MAX_Y - 1 && fits(nx, ny, nz) && !seen[id(nx, ny, nz)]) {
                        seen[id(nx, ny, nz)] = true;
                        queue.add(new int[]{nx, ny, nz});
                    }
                }
            }
            return seen;
        }

        static int id(int x, int y, int z) {
            return ((y - Descent.MIN_Y) * Descent.DEPTH + z) * Descent.WIDTH + x;
        }
    }

    public static void main(String[] args) throws InterruptedException {
        frame();
        sameSeedSameRun();
        cost();
        shops();
        enemies();
        // Every seed is a world of its own, so a few can be walked at the same time.
        Thread[] walkers = new Thread[Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 6)];
        AtomicInteger next = new AtomicInteger();
        for (int t = 0; t < walkers.length; t++) {
            walkers[t] = new Thread(() -> {
                for (int i = next.getAndIncrement(); i < SEEDS; i = next.getAndIncrement()) {
                    try {
                        run(Rand.mix(4711, i));
                    } catch (RuntimeException e) {
                        check(false, "seed " + i + " threw " + e);
                    }
                }
            });
            walkers[t].start();
        }
        for (Thread walker : walkers) {
            walker.join();
        }
        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void frame() {
        check(Bottom.BOTTOM - Descent.RIM >= Descent.MIN_Y, "the stack fits the dimension");
        check(Bottom.BOTTOM - Descent.MIN_Y < 32, "without much to spare");
        check(Area.at(Bottom.TOP - 1).equals(Area.CAUSEWAY) && Area.at(Bottom.DECK).equals(Area.CAUSEWAY)
                && Area.at(Bottom.VAULT_FLOOR).equals(Area.VAULT) && Area.at(Bottom.TOP).equals(Area.REST_ROOM), "areas of the bottom");
        check(LayerStyle.ALL.stream().map(LayerStyle::id).distinct().count() == Descent.LAYERS, "every layer has its own id");
        for (int i = 0; i < Descent.LAYERS; i++) {
            check(Area.at(Descent.layerTop(i) - 1).id().equals(LayerStyle.ALL.get(i).id())
                    && Area.at(Descent.layerBottom(i)).id().equals(LayerStyle.ALL.get(i).id())
                    && Area.at(new RestRoom(i).floor()).equals(Area.REST_ROOM), "areas of layer " + i);
        }
        check(Area.at(Descent.GROUND).equals(Area.GULLY) && Area.at(0).equals(Area.GULLY), "the start is an area too");
        Tally tally = Tally.NONE.kill().tick().at(-130).at(-90).withGold(7);
        check(tally.equals(new Tally(1, 1, -130, 7)) && tally.depth() == Descent.GROUND + 130
                && tally.area().equals(Area.at(-130)), "what a run comes to: " + tally);
        check(new Tally(20 * 249, 0, 0, 0).time().equals("4:09") && new Tally(20 * 3849, 0, 0, 0).time().equals("1:04:09"),
                "how long it took");
        check(HeartRules.found(0) == HeartRules.FOUND && HeartRules.found(1) == 2 * HeartRules.FOUND
                && HeartRules.found(2) > HeartRules.found(1) && HeartRules.found(9) == 4 * HeartRules.FOUND
                && HeartRules.found(20) == HeartRules.found(9), "what found hearts give");
        check(Descent.MIN_Y % 16 == 0 && Descent.HEIGHT % 16 == 0, "the dimension is made of whole sections");
        check(Descent.slotAt(-1) == -1 && Descent.slotAt(0) == 0 && Descent.slotAt(Descent.DEPTH) == -1
                && Descent.slotAt(Descent.RUN_SPACING + 5) == 1, "which run a place belongs to");
        for (int world = -12; world <= 12; world++) {
            int left = Descent.originX(world);
            check(Descent.worldAt(left) == world && Descent.worldAt(left - 1) == world - 1 && !Descent.inGap(left)
                    && Descent.worldAt(left + Descent.WIDTH - 1) == world && !Descent.inGap(left + Descent.WIDTH - 1)
                    && Descent.inGap(left + Descent.WIDTH) && Descent.inGap(left - 1), "which world a place belongs to: " + world);
        }
        check(Descent.cursed(0) && Descent.cursed(Descent.RIM + 1) && !Descent.cursed(Descent.RIM + 3) && !Descent.cursed(80)
                && Descent.cursed(-0.5) && Descent.cursed(Descent.WIDTH + 10) && !Descent.cursed(-Descent.WORLD_SPACING + 80.0),
                "where the wall hurts");
        check(Area.GULLY.nameIn(0).equals("The Gully") && Area.GULLY.nameIn(-1).equals("The Gully, one world west")
                && Area.GULLY.nameIn(3).equals("The Gully, 3 worlds east"), "what places are called");
        check(Descent.WORLD_SPACING % 16 == 0 && Descent.RUN_SPACING % 16 == 0, "worlds and runs start at a chunk's edge");
        check(Descent.worldSeed(5, 0) == 5 && Descent.worldSeed(5, -1) != Descent.worldSeed(5, 1)
                && Descent.worldSeed(5, 1) != Descent.worldSeed(6, 1), "every world has its own seed");
        check(Descent.runSeed(5, 0) == 5 && Descent.runSeed(5, 1) != Descent.runSeed(5, 2), "every run has its own seed");
    }

    private static void sameSeedSameRun() {
        check(Arrays.equals(new RunPlan(1).column(3, 1), new RunPlan(1).column(3, 1)), "same seed, same blocks");
        check(!Arrays.equals(new RunPlan(1).column(3, 1), new RunPlan(2).column(3, 1)), "other seed, other blocks");
        check(new RunPlan(1).layer(0).spots().equals(new RunPlan(1).layer(0).spots()), "same seed, same spots");
    }

    private static void shops() {
        int withStaffs = 0;
        double[] average = new double[Descent.LAYERS];
        for (int seed = 0; seed < 400; seed++) {
            for (int rest = 0; rest < Descent.LAYERS; rest++) {
                Stock stock = Stock.of(seed, rest);
                withStaffs += stock.staffs() ? 1 : 0;
                check(stock.offers().size() == Stock.COLUMNS * (stock.staffs() ? 1 : 2), "a full shop");
                check(stock.offers().stream().filter(Stock.Offer::sale).count() == 1, "one offer at half price");
                check(stock.offers().stream().allMatch(o -> o.price() >= 10 && o.price() % 10 == 0
                        && (o.spell() == null) == stock.staffs()), "prices and goods");
                average[rest] += stock.offers().stream().mapToInt(Stock.Offer::price).average().orElseThrow() / 400;
            }
        }
        check(Math.abs(withStaffs - 200 * Descent.LAYERS) < 40 * Descent.LAYERS, "half of the shops sell staffs: " + withStaffs);
        for (int i = 1; i < average.length; i++) {
            check(average[i] > average[i - 1] * 1.1, "deeper shops ask more: " + i);
        }
        check(Stock.of(7, 0).equals(Stock.of(7, 0)), "same seed, same shop");
        System.out.println("average prices: " + Arrays.toString(Arrays.stream(average).mapToInt(a -> (int) a).toArray()));
        Stock more = Stock.of(7, 0, 9);
        check(more.offers().size() == Stock.MOST_COLUMNS * (more.staffs() ? 1 : 2)
                && more.offers().subList(0, Stock.of(7, 0).offers().size()).equals(Stock.of(7, 0).offers()),
                "a fuller shop holds the same things and more");
    }

    private static void enemies() {
        EnumSet<EnemyType> all = EnumSet.noneOf(EnemyType.class);
        for (int layer = 0; layer < Descent.LAYERS; layer++) {
            int empty = 0;
            Set<EnemyType> here = EnumSet.noneOf(EnemyType.class);
            for (int i = 0; i < 2000; i++) {
                Spot small = new Spot(Spot.Kind.SMALL, i, 0, 0, 0, Rand.mix(9, i));
                Spot big = new Spot(Spot.Kind.BIG, i, 0, 0, 0, Rand.mix(9, i));
                EnemyTable.Group group = EnemyTable.at(layer, small);
                empty += group == null ? 1 : 0;
                if (group != null) {
                    here.add(group.type());
                    check(group.count() >= 1 && group.count() <= 5, "a sensible group");
                }
                EnemyTable.Group strong = EnemyTable.at(layer, big);
                if (strong != null) {
                    here.add(strong.type());
                }
            }
            check(empty > 0 && empty < 800, "some spots stay empty in layer " + layer + ": " + empty + " of 2000");
            check(here.size() >= 3, "only a few kinds in layer " + layer + ": " + here);
            all.addAll(here);
        }
        all.addAll(java.util.Arrays.stream(EnemyType.values()).filter(t -> t.summoned() || t.guards()).toList());
        check(all.equals(EnumSet.allOf(EnemyType.class)), "every enemy lives somewhere, missing: "
                + EnumSet.complementOf(all));
        check(EnemyTable.at(0, new Spot(Spot.Kind.STAFF, 0, 0, 0, 0, 1)) == null, "no enemies on the pedestals");
    }

    private static void run(long seed) {
        String of = " (seed " + seed + ")";
        RunPlan plan = new RunPlan(seed);
        Grid grid = new Grid(plan);
        check(grid.fits(Descent.START_X, Descent.GROUND, Descent.START_Z)
                && grid.at(Descent.START_X, Descent.GROUND - 1, Descent.START_Z) != Mat.AIR, "standing at the start" + of);
        boolean[] seen = grid.reach(Descent.START_X, Descent.GROUND, Descent.START_Z);
        for (int i = 0; i < Descent.LAYERS; i++) {
            LayerPlan layer = plan.layer(i);
            RestRoom rest = plan.rest(i);
            String in = " in layer " + i + of;
            check(layer.portals().size() == 2, "two portals" + in);
            for (Spot p : layer.portals()) {
                check(seen[Grid.id(p.x(), p.y(), p.z())], "portal can be reached" + in);
                check(grid.at(p.x(), p.y() - 1, p.z()) == Mat.PORTAL, "portal is there" + in);
            }
            int lost = 0;
            int buried = 0;
            for (Spot s : layer.spots()) {
                lost += seen[Grid.id(s.x(), s.y(), s.z())] ? 0 : 1;
                buried += grid.at(s.x(), s.y() - 1, s.z()) == Mat.AIR ? 1 : 0;
            }
            check(layer.spots().stream().allMatch(s -> Area.at(s.y()).id().equals(LayerStyle.ALL.get(layer.layer).id())),
                    "nothing waits outside its layer" + in);
            check(lost == 0, lost + " spots can't be reached" + in);
            check(buried == 0, buried + " spots hang in the air" + in);
            check(layer.spots().stream().filter(s -> s.kind() == Spot.Kind.SMALL).count() >= 20, "enough enemies" + in);
            check(!seen[Grid.id(RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z)], "no way into the rest room but the portal" + in);
            // Through the portal.
            seen = grid.reach(RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z);
            restRoom(grid, seen, rest, in);
            watched(grid, rest, in);
            check(seen[Grid.id(RestRoom.ALTAR_X, rest.altarY(), RestRoom.MID_Z)], "altar can be reached" + in);
            check(grid.at(RestRoom.WAKE_X, rest.pedestalY(), RestRoom.WAKE_Z) == Mat.WAKING_STONE
                    && seen[Grid.id(RestRoom.WAKE_X, rest.pedestalY(), RestRoom.WAKE_Z - 1)]
                    && grid.fits(RestRoom.WAKE_X - 2, rest.pedestalY(), RestRoom.WAKE_Z - 2), "a stone to wake the dead" + in);
            for (int columns = Stock.COLUMNS; columns <= Stock.MOST_COLUMNS; columns++) {
                java.util.Set<Integer> taken = new java.util.HashSet<>();
                for (int c = 0; c < columns; c++) {
                    int x = RestRoom.shopX(c, columns);
                    check(taken.add(x) && grid.fits(x, rest.shopY(0), RestRoom.shopZ(0)) && grid.fits(x, rest.shopY(1), RestRoom.shopZ(1))
                            && seen[Grid.id(x, rest.shopFloor(), RestRoom.shopZ(0) + 1)], "room for the shop" + in);
                }
            }
            check(!seen[Grid.id(layer.portals().getFirst().x(), layer.portals().getFirst().y(),
                    layer.portals().getFirst().z())], "no way back up" + in);
        }
        bottom(grid, seen, of);
        // Nothing opens to the outside.
        boolean closed = true;
        for (int y = Descent.MIN_Y; y < 0; y++) {
            for (int x = 0; x < Descent.WIDTH; x++) {
                closed &= grid.at(x, y, 0) == Mat.DENSE && grid.at(x, y, Descent.DEPTH - 1) == Mat.DENSE;
            }
        }
        check(closed, "the rim is whole" + of);
        // To the sides stands cursed rock, all the way to the next world, and nobody finds anything where it hurts.
        boolean walled = true;
        boolean lid = true;
        for (int cx = 0; cx < Descent.WORLD_SPACING / 16; cx++) {
            for (int cz = 0; cz < Descent.DEPTH / 16; cz++) {
                boolean gap = cx * 16 >= Descent.WIDTH;
                byte[] column = plan.column(cx, cz);
                for (int i = 0; i < 256; i++) {
                    int x = cx * 16 + (i & 15);
                    int z = cz * 16 + (i >> 4);
                    boolean front = z < Descent.RIM || z >= Descent.DEPTH - Descent.RIM;
                    if (!gap && x >= Descent.RIM && x < Descent.WIDTH - Descent.RIM) {
                        // In between, nobody climbs out.
                        lid &= RunPlan.read(column, i & 15, Descent.MAX_Y - 1, i >> 4) == (front ? Mat.DENSE : Mat.LID);
                        lid &= front || RunPlan.read(column, i & 15, Descent.MAX_Y - 6, i >> 4) == Mat.AIR;
                        continue;
                    }
                    Mat want = front ? Mat.DENSE : Mat.CURSED;
                    for (int y = Descent.MIN_Y; y < Descent.MAX_Y; y++) {
                        walled &= RunPlan.read(column, i & 15, y, i >> 4) == want;
                    }
                    walled &= Descent.cursed(x + 0.5);
                }
            }
        }
        check(walled, "cursed rock to the sides" + of);
        check(lid, "closed at the top" + of);
        for (int i = 0; i < Descent.LAYERS; i++) {
            LayerPlan layer = plan.layer(i);
            check(java.util.stream.Stream.concat(layer.spots().stream(), layer.portals().stream())
                    .noneMatch(p -> Descent.cursed(p.x() - 0.5) || Descent.cursed(p.x() + 1.5)), "nothing waits where it hurts, layer " + i + of);
        }
    }

    /** Its rooms in Noita's order, each where players can stand, and nothing of it open to the outside. */
    private static void restRoom(Grid grid, boolean[] seen, RestRoom rest, String in) {
        int z = RestRoom.MID_Z;
        check(grid.at(RestRoom.ARRIVE_X, rest.arriveY() - 1, z) == Mat.TILE && rest.arriveY() < rest.floor(), "arriving in the dip" + in);
        check(grid.at(RestRoom.STATUE_X, rest.floor(), RestRoom.STATUE_Z) == Mat.STAFF_STATUE_LOW
                && grid.at(RestRoom.STATUE_X, rest.floor() + 2, RestRoom.STATUE_Z) == Mat.STAFF_STATUE_TOP
                && grid.at(RestRoom.STATUE_X, rest.floor() - 1, RestRoom.STATUE_Z) == Mat.TILE, "the statue at the entrance" + in);
        check(grid.at(RestRoom.LEDGE_X0, rest.altarFloor(), z) == Mat.GLOBE_STATUE_LOW
                && grid.at(RestRoom.LEDGE_X0, rest.altarFloor() + 2, z) == Mat.GLOBE_STATUE_TOP, "the statue before the exit" + in);
        for (int x : new int[]{RestRoom.HEART_X, RestRoom.REFRESH_X}) {
            check(seen[Grid.id(x, rest.pedestalY(), z)] && grid.at(x, rest.pedestalY() - 1, z) == Mat.GOLD_GLYPH, "healing on the pedestal" + in);
        }
        for (int x : new int[]{57, 69}) {
            boolean deep = true;
            for (int side = RestRoom.Z0; side < RestRoom.Z1; side++) {
                deep &= grid.at(x, rest.floor() - 1, side) == Mat.WATER && grid.at(x, rest.floor() - 6, side) == Mat.WATER;
            }
            check(deep && seen[Grid.id(x, rest.floor(), z)], "a deep pool to either side of it" + in);
        }
        check(seen[Grid.id(84, rest.shopFloor(), z)] && rest.shopFloor() < rest.floor() && rest.altarFloor() < rest.shopFloor() - 2,
                "the shop a little lower, the altar's room much" + in);
        check(seen[Grid.id(RestRoom.REROLL_X, rest.rerollY(), z)] && grid.at(RestRoom.REROLL_X, rest.rerollY() - 1, z) != Mat.AIR,
                "the reroll stone's ledge" + in);
        check(seen[Grid.id(RestRoom.LEDGE_X0 + 1, rest.ledgeY(), z)] && grid.at(RestRoom.LEDGE_X0 + 1, rest.ledgeY() - 1, z) == Mat.TILE
                && rest.ledgeY() - rest.altarFloor() == 9, "the ledge on the way out" + in);
        int[] g = rest.gate();
        int gate = 0;
        int around = 0;
        for (int x = g[0]; x < g[3]; x++) {
            for (int gz = g[2] - 1; gz <= g[5]; gz++) {
                for (int y = g[1] - 1; y <= g[4]; y++) {
                    boolean inside = gz >= g[2] && gz < g[5] && y >= g[1] && y < g[4];
                    gate += inside && grid.at(x, y, gz) == Mat.AIR ? 1 : 0;
                    around += !inside && grid.at(x, y, gz) == Mat.AIR ? 1 : 0;
                }
            }
        }
        check(gate == (g[3] - g[0]) * (g[4] - g[1]) * (g[5] - g[2]) && around == 0, "what falls shut closes all of the way" + in);
        check(grid.at(RestRoom.CRYSTAL_X, rest.crystalY(), z) == Mat.WORM_CRYSTAL && !seen[Grid.id(RestRoom.CRYSTAL_X + 1, rest.crystalY() - 1, z)]
                && grid.at(75, rest.crystalY(), z) == Mat.LOOSE_BRICK, "the closed chamber" + in);
        boolean whole = true;
        for (int x = Descent.RIM; x < Descent.WIDTH - Descent.RIM; x++) {
            for (int gz = Descent.RIM; gz < Descent.DEPTH - Descent.RIM; gz++) {
                boolean shaft = x >= RestRoom.SHAFT_X0 - 3 && x < RestRoom.SHAFT_X1 + 3;
                whole &= shaft || grid.at(x, Descent.restBottom(rest.layer()), gz) == Mat.DENSE;
                whole &= grid.at(x, rest.highest(), gz) == Mat.BRICK;
            }
        }
        check(whole, "closed above and below" + in);
    }

    /** The bricks the gods watch: whole in every run, and whoever digs out anywhere but by the way out breaks one. */
    private static void watched(Grid grid, RestRoom rest, String in) {
        java.util.Set<Integer> shell = new java.util.HashSet<>();
        boolean brick = true;
        for (int[] w : rest.watched()) {
            brick &= grid.at(w[0], w[1], w[2]) == Mat.BRICK;
            shell.add(Grid.id(w[0], w[1], w[2]));
        }
        check(brick, "only bricks are watched" + in);
        int bottom = Descent.restBottom(rest.layer());
        ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{RestRoom.ALTAR_X, rest.altarY(), RestRoom.MID_Z}));
        java.util.Set<Integer> seen = new java.util.HashSet<>(Set.of(Grid.id(RestRoom.ALTAR_X, rest.altarY(), RestRoom.MID_Z)));
        boolean out = false;
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int[] s : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int x = p[0] + s[0];
                int y = p[1] + s[1];
                int z = p[2] + s[2];
                // The passage up to the ledge is not watched, as in Noita.
                boolean passage = x >= RestRoom.WAY_X0 && y >= rest.ledgeY() - 1 && z >= RestRoom.WAY_Z0 - 2 && z < RestRoom.WAY_Z1 + 2;
                if (passage || shell.contains(Grid.id(x, y, z)) || !seen.add(Grid.id(x, y, z))) {
                    continue;
                }
                if (y <= bottom || y >= bottom + Descent.REST_HEIGHT - 1 || x < RestRoom.X0 - 4 || x >= RestRoom.SHAFT_X0) {
                    out = true;
                    continue;
                }
                queue.add(new int[]{x, y, z});
            }
        }
        check(!out && seen.contains(Grid.id(RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z)), "nobody digs out unseen" + in);
    }

    /** The last room and the chamber under it. {@code seen}: from the last rest room. */
    private static void bottom(Grid grid, boolean[] seen, String of) {
        int z = Bottom.MID_Z;
        check(seen[Grid.id(RestRoom.SHAFT_X0 + 2, Bottom.LOW, z)], "the shaft leads onto the bridge" + of);
        boolean whole = true;
        for (int x = Bottom.MID_X + 1; x < RestRoom.SHAFT_X1; x++) {
            whole &= seen[Grid.id(x, Bottom.deck(x), z)] && grid.at(x, Bottom.deck(x) - 1, z) != Mat.AIR
                    || Math.abs(x - Bottom.MID_X) <= 4;
        }
        check(whole, "which goes all the way to the middle" + of);
        check(grid.at(Bottom.MID_X, Bottom.DECK, z) == Mat.PEDESTAL && grid.at(Bottom.MID_X, Bottom.DECK + 1, z) == Mat.AIR
                && grid.fits(Bottom.BACK_X, Bottom.DECK, z), "where it lies" + of);
        int inTheWay = 0;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = -6; dy <= 10; dy++) {
                    inTheWay += grid.at(Bottom.MID_X + dx, Bottom.HOME_Y + dy, z + dz) == Mat.AIR ? 0 : 1;
                }
            }
        }
        check(inTheWay == 0, inTheWay + " blocks in the boss's way" + of);
        double far = Math.hypot(RestRoom.SHAFT_X1 - Bottom.MID_X, Bottom.TOP + 5 - Bottom.HOME_Y);
        check(far < 81, "nobody on the way in is so far off that it comes after them: " + far);
        check(Bottom.loose().size() > 60 && Bottom.loose().stream().allMatch(b -> grid.at(b[0], b[1], b[2]) != Mat.AIR
                && grid.at(b[0], b[1], b[2]) != Mat.LAVA), "what comes loose is there" + of);
        int lava = 0;
        for (int x = 40; x < 120; x++) {
            lava += grid.at(x, Bottom.LAVA_TOP - 1, z) == Mat.LAVA ? 1 : 0;
        }
        check(lava > 60, "lava under it all: " + lava + of);
        check(!seen[Grid.id(Bottom.VAULT_ARRIVE_X, Bottom.VAULT_FLOOR, z)], "no way into the chamber but the portal" + of);
        boolean[] vault = grid.reach(Bottom.VAULT_ARRIVE_X, Bottom.VAULT_FLOOR, z);
        check(vault[Grid.id(Bottom.MACHINE_X - 2, Bottom.vaultFloor(Bottom.MACHINE_X - 2, z), z)]
                && grid.at(Bottom.MACHINE_X, Bottom.MACHINE_Y, z) == Mat.ATHANOR, "and in it the machine can be reached" + of);
        check(!vault[Grid.id(Bottom.MID_X + 2, Bottom.DECK, z)], "nor out of it" + of);
    }

    private static void cost() {
        long t = System.nanoTime();
        RunPlan plan = new RunPlan(99);
        double planMs = (System.nanoTime() - t) / 1e6;
        int n = Descent.WIDTH / 16 * (Descent.DEPTH / 16);
        double each = Double.MAX_VALUE;
        // The fastest of three: whatever else the computer is doing only ever makes it slower.
        for (int pass = 0; pass < 3; pass++) {
            t = System.nanoTime();
            for (int cx = 0; cx < Descent.WIDTH / 16; cx++) {
                for (int cz = 0; cz < Descent.DEPTH / 16; cz++) {
                    plan.column(cx, cz);
                }
            }
            each = Math.min(each, (System.nanoTime() - t) / 1e6 / n);
        }
        int small = 0;
        int staffs = 0;
        for (int i = 0; i < 40; i++) {
            LayerPlan l = new RunPlan(i).layer(0);
            small += (int) l.spots().stream().filter(s -> s.kind() == Spot.Kind.SMALL).count();
            staffs += (int) l.spots().stream().filter(s -> s.kind() == Spot.Kind.STAFF).count();
        }
        double[] flasks = new double[Descent.LAYERS];
        for (int i = 0; i < 40; i++) {
            for (int layer = 0; layer < Descent.LAYERS; layer++) {
                flasks[layer] += new RunPlan(i).layer(layer).spots().stream()
                        .filter(s -> s.kind() == Spot.Kind.FLASK).count() / 40.0;
            }
        }
        System.out.println("flasks by layer: " + java.util.Arrays.toString(flasks));
        check(flasks[0] > 1.5 && flasks[1] < flasks[0] / 3 && flasks[2] > flasks[3], "most flasks in layers 1 and 3");
        System.out.printf("plan %.1f ms, %d chunks at %.1f ms each; first layer on average: %.1f enemy spots, %.1f staffs%n",
                planMs, n, each, small / 40.0, staffs / 40.0);
        check(each < 60, "a chunk is worked out in " + each + " ms");
    }

    private WorldSelfTest() {
    }
}
