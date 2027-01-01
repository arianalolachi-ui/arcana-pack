package dev.arcana.world.gametest;

import dev.arcana.bestiary.engine.Depth;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.materials.flask.FlaskItem;
import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.EnemyTable;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.engine.Stock;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.rest.Pickup;
import dev.arcana.world.rest.RestRooms;
import dev.arcana.world.rest.StaffEditing;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The worlds beside the main one, and the wall between them: a part of the one long test in {@link DescentGameTest}. */
final class ParallelChecks {

    private static final int MAIN = Descent.MAIN_WORLD;
    private static final int EAST = 1;
    private static final int DEEP = 5;
    private static final List<SpellDef> DIGGERS = List.of(Spells.DIGGING_BOLT, Spells.ROCK_BREAKER, Spells.LIGHT_CHISEL);

    private final GameTestHelper t;
    private final MinecraftServer server;
    private final ServerLevel level;
    private final ServerPlayer ann;
    private final ServerPlayer ben;
    private final RestRoom rest = new RestRoom(0);
    private Spot find;
    private Lying flask;
    private Spot tough;
    private Vec3 edge;
    private ArcanaEnemy enemy;

    ParallelChecks(GameTestHelper t, ServerPlayer ann, ServerPlayer ben) {
        this.t = t;
        this.server = t.getLevel().getServer();
        this.level = Runs.level(server);
        this.ann = ann;
        this.ben = ben;
    }

    /** Starts at the beginning of a run with both in it, and leaves both there. */
    GameTestSequence play(GameTestSequence sequence) {
        return sequence
                .thenExecute(() -> {
                    RunPlan main = Runs.plan(server);
                    RunPlan east = Runs.plan(server, EAST);
                    t.assertTrue(main.seed() != east.seed() && Runs.plan(server, -1).seed() != east.seed(), "seeds of their own");
                    DescentGameTest.blocksFollowThePlan(t, server, level, EAST, 4, east);
                    DescentGameTest.blocksFollowThePlan(t, server, level, -1, 4, Runs.plan(server, -1));
                    DescentGameTest.blocksFollowThePlan(t, server, level, MAIN, Descent.WIDTH / 16, main);
                    find = east.layer(0).spots().stream().filter(s -> s.kind() == Spot.Kind.STAFF).findFirst().orElseThrow();
                    DescentGameTest.keepAwake(level, Runs.block(server, EAST, find.x(), find.y(), find.z()));
                    Runs.move(ann, EAST, find.x(), find.y(), find.z());
                })
                .thenWaitUntil(() -> t.assertTrue(state().isUsed(EAST, 0, find.index()), "what lies there is there"))
                .thenExecute(() -> {
                    t.assertTrue(!state().isUsed(MAIN, 0, find.index()), "and only there");
                    flask = java.util.stream.IntStream.range(1, 40).mapToObj(world -> spotOf(world, Spot.Kind.FLASK))
                            .filter(java.util.Objects::nonNull).findFirst().orElseThrow();
                    DescentGameTest.keepAwake(level, Runs.block(server, flask.world(), flask.spot().x(), flask.spot().y(), flask.spot().z()));
                    Runs.move(ann, flask.world(), flask.spot().x() - 2, flask.spot().y() - 1, flask.spot().z());
                })
                .thenWaitUntil(() -> t.assertTrue(state().isUsed(flask.world(), 0, flask.spot().index()), "a flask is put there"))
                .thenExecute(() -> {
                    Vec3 at = Runs.at(server, flask.world(), flask.spot().x(), flask.spot().y(), flask.spot().z());
                    Pickup lying = level.getEntitiesOfClass(Pickup.class, AABB.ofSize(at, 2, 2, 2)).getFirst();
                    t.assertTrue(!FlaskItem.contents(lying.stack()).isEmpty(), "with something in it");
                    lying.interact(ann, InteractionHand.MAIN_HAND, Vec3.ZERO);
                    t.assertTrue(lying.isRemoved() && ann.getInventory().contains(s -> s.getItem() instanceof FlaskItem), "and taken");
                    // Someone who is tougher in the sixth layer than in the first.
                    tough = Runs.plan(server, EAST).layer(DEEP).spots().stream().filter(s -> {
                        EnemyTable.Group group = EnemyTable.at(DEEP, s);
                        return group != null && Depth.health(group.type(), DEEP) > Depth.health(group.type(), 0);
                    }).findFirst().orElseThrow();
                    DescentGameTest.keepAwake(level, Runs.block(server, EAST, tough.x(), tough.y(), tough.z()));
                    Runs.move(ann, EAST, tough.x(), tough.y(), tough.z());
                })
                .thenWaitUntil(() -> t.assertTrue(state().isUsed(EAST, DEEP, tough.index()), "deep down somebody waits"))
                .thenExecute(() -> {
                    EnemyType kind = EnemyTable.at(DEEP, tough).type();
                    Vec3 at = Runs.at(server, EAST, tough.x(), tough.y(), tough.z());
                    List<ArcanaEnemy> there = level.getEntitiesOfClass(ArcanaEnemy.class, AABB.ofSize(at, 6, 6, 6), e -> e.kind() == kind);
                    t.assertTrue(!there.isEmpty() && there.stream().allMatch(e -> e.getMaxHealth() == (float) Depth.health(kind, DEEP)),
                            kind + " is as tough as its layer makes it");
                    level.getEntitiesOfClass(ArcanaEnemy.class, AABB.ofSize(at, 100, 60, 100)).forEach(ArcanaEnemy::discard);
                    // The way down leads to the main world's rest room.
                    Spot portal = Runs.plan(server, EAST).layer(0).portals().getFirst();
                    Runs.move(ann, EAST, portal.x(), portal.y(), portal.z());
                })
                .thenWaitUntil(() -> t.assertTrue(ann.position().distanceTo(
                        Runs.at(server, RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z)) < 2, "to the main world's rest room"))
                .thenExecute(() -> {
                    t.assertTrue(state().isPrepared(MAIN, 0) && !state().isPrepared(EAST, 0), "which is made for her");
                    DescentGameTest.keepAwake(level, Runs.block(server, EAST, RestRoom.ALTAR_X, rest.altarY(), RestRoom.MID_Z));
                    DescentGameTest.keepAwake(level, Runs.block(server, EAST, RestRoom.HEART_X, rest.pedestalY(), RestRoom.MID_Z));
                    DescentGameTest.keepAwake(level, Runs.block(server, EAST, 84, rest.shopFloor(), RestRoom.MID_Z));
                    // The one beside it is reached from below. From down there it is not yet hers.
                    Runs.move(ann, EAST, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 4, RestRoom.MID_Z);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    t.assertTrue(!state().isPrepared(EAST, 0) && !state().isClosed(EAST, 0), "not made, and open");
                    Runs.move(ann, EAST, RestRoom.LEDGE_X0 + 1, rest.ledgeY(), RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isPrepared(EAST, 0), "made when she comes in"))
                .thenWaitUntil(() -> t.assertValueEqual(RestRooms.pickups(server, level, EAST, rest).size(),
                        2 + Stock.of(Runs.plan(server, EAST).seed(), 0).offers().size(), "heart, font and a shop of its own"))
                .thenWaitUntil(() -> t.assertTrue(!PerkAltars.perksAt(level, RestRooms.altar(server, EAST, rest)).isEmpty(), "and perks"))
                .thenExecute(() -> {
                    Runs.move(ann, EAST, RestRoom.HEART_X, rest.pedestalY(), RestRoom.MID_Z + 4);
                    t.assertTrue(StaffEditing.allowed(ann), "staffs can be changed there");
                    Runs.move(ann, EAST, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 4, RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isClosed(EAST, 0), "it closes behind her, though Ben is above in the main world"))
                .thenWaitUntil(() -> DescentGameTest.there(t, ann))
                .thenExecute(() -> {
                    t.assertTrue(!state().isClosed(MAIN, 0), "the main world's waits for Ben");
                    t.assertTrue(RestRooms.pickups(server, level, EAST, rest).isEmpty(), "what was left there is gone");
                    digging();
                    hurting();
                })
                .thenWaitUntil(() -> t.assertTrue(ann.getHealth() <= 90 && enemy.getHealth() < enemy.getMaxHealth(),
                        "the wall hurts her and enemies"))
                .thenWaitUntil(this::dug)
                .thenExecute(() -> {
                    enemy.discard();
                    Runs.move(ann, EAST, Descent.START_X, Descent.GROUND, Descent.START_Z);
                    ann.setHealth(60);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    t.assertValueEqual(ann.getHealth(), 60.0F, "not away from it");
                    for (int world = 2; world <= 12; world++) {
                        Runs.plan(server, world);
                    }
                    t.assertTrue(Runs.generator(server).plansHeld() > 10, "many worlds looked at");
                })
                .thenWaitUntil(() -> t.assertTrue(Runs.generator(server).plansHeld() <= 5, "and forgotten"))
                .thenExecute(() -> {
                    Runs.start(server);
                    t.assertTrue(!state().isClosed(EAST, 0) && !state().isUsed(EAST, 0, find.index()), "a new run has new worlds");
                    t.assertValueEqual(Runs.worldOf(ann), MAIN, "and starts in the main one");
                });
    }

    /** Fires each at a piece of wall of its own, with room in front of it. */
    private void digging() {
        for (int i = 0; i < DIGGERS.size(); i++) {
            BlockPos wall = wall(i);
            BlockPos.betweenClosed(wall.offset(-3, -1, -1), wall.offset(-1, 1, 1))
                    .forEach(p -> level.setBlockAndUpdate(p, WorldBlocks.state(Mat.AIR)));
            level.setBlockAndUpdate(wall, WorldBlocks.state(Mat.CURSED));
            CastManager.fireFrom(ann, Vec3.atCenterOf(wall).add(-1.5, 0, 0), new Vec3(1, 0, 0), DIGGERS.get(i));
        }
    }

    private void dug() {
        for (int i = 0; i < DIGGERS.size(); i++) {
            BlockPos wall = wall(i);
            // Not "is it air": now and then digging leaves rubble behind (materials/world/Loose).
            t.assertTrue(level.getBlockState(wall).is(WorldBlocks.state(Mat.CURSED).getBlock()) == (DIGGERS.get(i) != Spells.LIGHT_CHISEL),
                    DIGGERS.get(i).displayName() + " on cursed rock leaves " + level.getBlockState(wall) + "; Ann at "
                            + ann.position() + " with " + ann.getHealth() + " health and " + PerkManager.run(server).perksOf(ann.getUUID())
                            + "; near it " + level.getEntities((Entity) null, new AABB(wall).inflate(8), e -> true));
        }
    }

    private BlockPos wall(int i) {
        return Runs.block(server, EAST, 60 + 10 * i, Descent.GROUND + 30, Descent.START_Z);
    }

    /** Ann and an enemy right beside the wall, on a ledge in the gully. */
    private void hurting() {
        BlockPos ledge = Runs.block(server, EAST, Descent.RIM + 1, Descent.GROUND + 30, Descent.START_Z);
        BlockPos.betweenClosed(ledge.offset(-1, 0, -3), ledge.offset(1, 3, 3))
                .forEach(p -> level.setBlockAndUpdate(p, WorldBlocks.state(Mat.AIR)));
        BlockPos.betweenClosed(ledge.offset(-1, -1, -3), ledge.offset(1, -1, 3))
                .forEach(p -> level.setBlockAndUpdate(p, WorldBlocks.state(Mat.BRICK)));
        DescentGameTest.keepAwake(level, ledge);
        edge = Vec3.atBottomCenterOf(ledge);
        ann.setHealth(100);
        ann.hasChangedDimension();
        ann.getAbilities().invulnerable = false;
        ann.teleportTo(edge.x, edge.y, edge.z);
        ann.hasChangedDimension();
        enemy = DescentGameTest.enemy(level, EnemyType.CRAGBACK, edge.add(0, 0, 2));
    }

    private record Lying(int world, Spot spot) {
    }

    private Lying spotOf(int world, Spot.Kind kind) {
        return Runs.plan(server, world).layer(0).spots().stream().filter(s -> s.kind() == kind).findFirst()
                .map(s -> new Lying(world, s)).orElse(null);
    }

    private RunState state() {
        return Runs.state(server);
    }
}
