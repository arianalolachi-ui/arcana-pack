package dev.arcana.world.gametest;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.arcana.bestiary.api.Guardians;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Spells;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.run.Gods;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import dev.arcana.world.run.WormCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/** What makes the gods angry and what doesn't, and the crystal that keeps worms out. Part of the one run test, see {@link DescentGameTest}. */
final class GodsChecks {

    private static final int MAIN = Descent.MAIN_WORLD;
    /** Longer than it takes to look at every watched brick, and to close a room. */
    private static final int A_WHILE = 30;
    private static final List<Mat> TARGETS = List.of(Mat.BRICK, Mat.TILE, Mat.GREEN_GLYPH, Mat.WAKING_STONE);

    private final GameTestHelper t;
    private final MinecraftServer server;
    private final ServerLevel level;
    private ServerPlayer eve;
    private ServerPlayer fay;
    private ArcanaEnemy worm;

    GodsChecks(GameTestHelper t) {
        this.t = t;
        this.server = t.getLevel().getServer();
        this.level = Runs.level(server);
    }

    GameTestSequence play(GameTestSequence sequence) {
        return sequence
                .thenExecute(() -> {
                    eve = DescentGameTest.player(t, new GameProfile(UUID.randomUUID(), "Eve"));
                    fay = DescentGameTest.player(t, new GameProfile(UUID.randomUUID(), "Fay"));
                    Runs.start(server);
                    Gods.said();
                    go(0);
                })
                // Nothing flies in a chunk that is still asleep.
                .thenWaitUntil(() -> t.assertTrue(level.isPositionEntityTicking(target(0)) && level.isPositionEntityTicking(target(3)), "awake"))
                .thenWaitUntil(() -> DescentGameTest.there(t, eve))
                .thenExecute(() -> {
                    for (int i = 0; i < TARGETS.size(); i++) {
                        BlockPos.betweenClosed(target(i).offset(-3, -1, -1), target(i).offset(-1, 1, 1))
                                .forEach(p -> level.setBlockAndUpdate(p, WorldBlocks.state(Mat.AIR)));
                        level.setBlockAndUpdate(target(i), WorldBlocks.state(TARGETS.get(i)));
                        CastManager.fireFrom(eve, Vec3.atCenterOf(target(i)).add(-1.5, 0, 0), new Vec3(1, 0, 0), Spells.LIGHT_CHISEL);
                    }
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    for (int i = 0; i < TARGETS.size(); i++) {
                        // Not "is it air": now and then digging leaves rubble behind (materials/world/Loose).
                        BlockState left = level.getBlockState(target(i));
                        t.assertTrue(left.is(WorldBlocks.state(TARGETS.get(i)).getBlock()) == (i >= 2),
                                "Light Chisel on " + TARGETS.get(i) + " leaves " + left);
                    }
                    quiet("just being in a rest room");
                    // Everything inside, and the bricks near the surface.
                    RestRoom room = new RestRoom(0);
                    BlockPos statue = Runs.block(level.getServer(), MAIN, RestRoom.STATUE_X, room.floor(), RestRoom.STATUE_Z);
                    t.assertTrue(level.getBlockState(statue) == WorldBlocks.state(Mat.STAFF_STATUE_LOW)
                            && level.getBlockState(statue.above(2)) == WorldBlocks.state(Mat.STAFF_STATUE_TOP), "a statue at the entrance");
                    level.setBlockAndUpdate(statue.above(), WorldBlocks.state(Mat.AIR));
                    t.assertTrue(level.getBlockState(statue).isAir() && level.getBlockState(statue.above(2)).isAir(), "it breaks as one");
                    for (int x = RestRoom.X0; x < RestRoom.LEDGE_X0; x += 7) {
                        for (int z : new int[]{RestRoom.Z0 - 1, RestRoom.Z1, RestRoom.MID_Z}) {
                            for (int y = room.lowest(); y < room.highest(); y++) {
                                gone(x, y, z);
                            }
                        }
                    }
                    gone(75, room.crystalY(), RestRoom.MID_Z);
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    quiet("breaking what is not watched");
                    below(0);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isClosed(MAIN, 0), "it falls shut"))
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    quiet("the room's own closing");
                    breakWatched(0, 40);
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    quiet("breaking a closed room");
                    go(1);
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    t.assertTrue(guardians().isEmpty(), "nobody waits as long as nothing was broken");
                    breakWatched(1, 0);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isDamaged(MAIN, 1), "it is noticed"))
                .thenWaitUntil(() -> waits(1, EnemyType.KEEPER))
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "You have angered the Gods", "the first time");
                    waits(1, EnemyType.KEEPER);
                    breakWatched(1, 500);
                    breakWatched(1, 1500);
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "", "said once for a rest room");
                    waits(1, EnemyType.KEEPER);
                    kill(guardians().getFirst());
                    t.assertTrue(state().guardians() == 1 && Gods.said().isEmpty(), "one killed");
                    go(2);
                    t.assertValueEqual(Gods.said(), "", "it waits there without a word");
                })
                .thenIdle(A_WHILE)
                // A guardian too is listed only once its chunk is awake.
                .thenWaitUntil(() -> waits(2, EnemyType.KEEPER))
                .thenExecute(() -> breakWatched(2, 900))
                .thenWaitUntil(() -> t.assertTrue(state().isDamaged(MAIN, 2), "noticed there too"))
                .thenWaitUntil(() -> waits(2, EnemyType.KEEPER))
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "You have angered the Gods", "in the next room");
                    waits(2, EnemyType.KEEPER);
                    savedAndRead();
                    kill(guardians().getFirst());
                    t.assertValueEqual(Gods.said(), "", "two killed");
                    // Sent, not by anything the gods did: it counts all the same.
                    kill(Guardians.send(level, above(2), false));
                    t.assertValueEqual(Gods.said(), "The Gods are enraged", "the third");
                    kill(Guardians.send(level, above(2), false));
                    t.assertValueEqual(Gods.said(), "The Gods are enraged", "and every one after it");
                    go(3);
                    // In the rock under the room, with the crystal well above it.
                    worm = DescentGameTest.enemy(level, EnemyType.GRITWORM, crystalAt(3).add(0, -25, 0));
                    BlockPos.betweenClosed(worm.blockPosition().offset(-6, -14, -6), worm.blockPosition().offset(6, 4, 6))
                            .forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    double far = worm.position().distanceTo(crystalAt(3));
                    t.assertTrue(far > 26.5 && worm.getDeltaMovement().y < 0, "the crystal drives a worm away: " + far);
                    worm.discard();
                    crystal();
                })
                .thenIdle(A_WHILE)
                .thenWaitUntil(() -> waits(3, EnemyType.WROTH_KEEPER))
                .thenExecute(() -> {
                    t.assertTrue(!state().hasCrystal(MAIN, 3) && WormCrystals.near(level, crystalAt(3)) == null, "a broken crystal keeps nothing away");
                    t.assertValueEqual(Gods.said(), "", "the gods don't mind that");
                    breakWatched(3, 100);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isDamaged(MAIN, 3), "noticed"))
                .thenWaitUntil(() -> waits(3, EnemyType.WROTH_KEEPER))
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "The Gods are very angry with you", "after three deaths");
                    waits(3, EnemyType.WROTH_KEEPER);
                    int before = state().guardians();
                    kill(guardians().getFirst());
                    t.assertTrue(state().guardians() == before && Gods.said().isEmpty(), "the stronger one's own death is not counted");
                    Guardians.send(level, above(3), false);
                    PerkManager.take(fay, Perks.QUIET_HEAVENS);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertTrue(!state().isAngry() && guardians().getFirst().isFriend(), "peace, with those that are here too");
                    Guardians.clear(level);
                    go(4);
                    t.assertTrue(guardians().isEmpty(), "nobody waits any more");
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> breakWatched(4, 100))
                .thenWaitUntil(() -> t.assertTrue(state().isDamaged(MAIN, 4), "noticed"))
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "The Gods look the other way", "at peace");
                    t.assertTrue(!state().isAngry() && guardians().isEmpty(), "and nobody comes");
                    PerkManager.remove(server, Perks.QUIET_HEAVENS);
                    go(5);
                })
                .thenIdle(A_WHILE)
                .thenExecute(() -> {
                    t.assertTrue(guardians().isEmpty(), "damage in times of peace is forgotten");
                    breakWatched(5, 100);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isDamaged(MAIN, 5), "noticed"))
                .thenWaitUntil(() -> waits(5, EnemyType.WROTH_KEEPER))
                .thenExecute(() -> {
                    t.assertValueEqual(Gods.said(), "The Gods are very angry with you", "without the perk again");
                    waits(5, EnemyType.WROTH_KEEPER);
                    Runs.start(server);
                    t.assertTrue(!state().isAngry() && state().guardians() == 0 && !state().isDamaged(MAIN, 5)
                            && state().hasCrystal(MAIN, 3) && guardians().isEmpty(), "a new run knows nothing of it");
                    t.assertValueEqual(Gods.said(), "", "nothing is said about it");
                    DescentGameTest.leave(eve);
                    DescentGameTest.leave(fay);
                });
    }

    private void crystal() {
        Vec3 at = crystalAt(3);
        t.assertTrue(level.getBlockState(BlockPos.containing(at)).is(WorldBlocks.state(Mat.WORM_CRYSTAL).getBlock()), "a crystal under the shop");
        t.assertTrue(at.equals(WormCrystals.near(level, at.add(30, 20, 0))) && !at.equals(WormCrystals.near(level, at.add(0, 60, 0))),
                "it reaches some way, and no further");
        level.setBlock(BlockPos.containing(at), WorldBlocks.state(Mat.AIR), Block.UPDATE_CLIENTS);
    }

    private Vec3 crystalAt(int room) {
        return Vec3.atCenterOf(Runs.block(server, RestRoom.CRYSTAL_X, new RestRoom(room).crystalY(), RestRoom.MID_Z));
    }

    /** All of it, and a run of an older version can't go on. */
    private void savedAndRead() {
        JsonObject saved = RunState.CODEC.encodeStart(JsonOps.INSTANCE, state()).getOrThrow().getAsJsonObject();
        RunState copy = RunState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        t.assertTrue(copy.isAngry() && copy.isDamaged(MAIN, 2) && !copy.isDamaged(MAIN, 3) && copy.guardians() == state().guardians()
                && !copy.isOutdated(), "it is saved with the run");
        saved.remove("layout");
        t.assertTrue(RunState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().isOutdated(), "an old run is known as one");
    }

    private void quiet(String why) {
        t.assertTrue(Gods.said().isEmpty() && !state().isAngry() && guardians().isEmpty()
                && IntStream.range(0, Descent.LAYERS).noneMatch(i -> state().isDamaged(MAIN, i)), why + " angers nobody");
    }

    /** Whoever broke it, and without telling the blocks around it. */
    private void breakWatched(int room, int which) {
        List<int[]> watched = new RestRoom(room).watched();
        int[] w = watched.get(which % watched.size());
        gone(w[0], w[1], w[2]);
    }

    private void gone(int x, int y, int z) {
        level.setBlock(Runs.block(server, x, y, z), WorldBlocks.state(Mat.AIR), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void go(int room) {
        for (int x = 16; x < 144; x += 16) {
            DescentGameTest.keepAwake(level, Runs.block(server, x, 0, RestRoom.MID_Z));
        }
        for (ServerPlayer player : List.of(eve, fay)) {
            player.getAbilities().invulnerable = true;
            Runs.toRest(player, room);
        }
    }

    private void below(int room) {
        for (ServerPlayer player : List.of(eve, fay)) {
            Runs.move(player, RestRoom.SHAFT_X0 + 3, new RestRoom(room).leftBelow() - 2, RestRoom.MID_Z);
        }
    }

    private Vec3 above(int room) {
        return Runs.at(server, RestRoom.ALTAR_X, new RestRoom(room).altarY() + 4, RestRoom.MID_Z);
    }

    /** One guardian of this kind, and it is up there. */
    private void waits(int room, EnemyType kind) {
        List<ArcanaEnemy> all = guardians();
        t.assertTrue(all.size() == 1 && all.getFirst().kind() == kind && all.getFirst().position().distanceTo(above(room)) < 40
                && all.getFirst().getY() > new RestRoom(room).leftBelow(), "one " + kind + " in rest room " + room + ", not " + all);
    }

    private List<ArcanaEnemy> guardians() {
        List<ArcanaEnemy> all = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (e instanceof ArcanaEnemy enemy && enemy.isAlive() && enemy.kind().guards()) {
                all.add(enemy);
            }
        });
        return all;
    }

    private void kill(ArcanaEnemy enemy) {
        enemy.kill(level);
        t.assertTrue(!enemy.isAlive(), "killed");
    }

    private BlockPos target(int i) {
        return Runs.block(server, 60 + 10 * i, Descent.GROUND + 30, Descent.START_Z);
    }

    private RunState state() {
        return Runs.state(server);
    }
}
