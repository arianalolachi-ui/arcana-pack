package dev.arcana.world.gametest;

import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The descent in a real headless world: {@code ./gradlew :world:runLoadCheck}. There is one run per server, so
 * everything that plays in it is one test after the other in {@link #aRunFromTopToBottom}.
 */
public class DescentGameTest {

    private static ServerPlayer player(GameTestHelper t) {
        ServerPlayer p = t.makeMockServerPlayerInLevel();
        p.getAbilities().invulnerable = false;
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return p;
    }

    @GameTest
    public void theDimensionIsThere(GameTestHelper t) {
        ServerLevel level = Runs.level(t.getLevel().getServer());
        t.assertTrue(level != null, "the descent dimension exists");
        t.assertValueEqual(level.getMinY(), Descent.MIN_Y, "its lowest y");
        t.assertValueEqual(level.getHeight(), Descent.HEIGHT, "its height");
        t.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void aRunFromTopToBottom(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        List<ServerPlayer> players = new ArrayList<>(List.of(player(t), player(t)));
        ServerPlayer ann = players.get(0);
        ServerPlayer ben = players.get(1);
        Runs.start(server);
        ServerLevel level = Runs.level(server);
        RunPlan plan = Runs.plan(server);
        RunState state = Runs.state(server);
        RestRoom rest = plan.rest(0);
        t.startSequence()
                .thenExecute(() -> {
                    t.assertValueEqual(plan.seed(), Descent.runSeed(level.getSeed(), state.slot()), "the run's seed");
                    for (ServerPlayer p : players) {
                        t.assertTrue(p.level() == level, "everyone is in the descent");
                        t.assertTrue(p.position().distanceTo(Runs.at(server, Descent.START_X, Descent.GROUND, Descent.START_Z)) < 0.1,
                                "at the start");
                        t.assertValueEqual(p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count(), 2L,
                                "starting staffs");
                    }
                    blocksFollowThePlan(t, server, level, plan);
                    Spot portal = plan.layer(0).portals().get(1);
                    Runs.move(ann, portal.x(), portal.y(), portal.z());
                })
                .thenWaitUntil(() -> t.assertTrue(at(server, ann, RestRoom.ARRIVE_X, rest.floor(), RestRoom.MID_Z),
                        "the portal leads to the rest room"))
                .thenExecute(() -> {
                    t.assertValueEqual(state.deepest(), 0, "the deepest rest room reached");
                    // Ann goes on alone; Ben is still up in the first layer.
                    Runs.move(ann, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 2, RestRoom.MID_Z);
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    t.assertTrue(!state.isClosed(0) && open(server, level, rest), "it stays open for Ben");
                    Runs.toRest(ben, 0);
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    t.assertTrue(!state.isClosed(0), "and while he is in it");
                    Runs.move(ben, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 2, RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(state.isClosed(0), "it closes behind the last one"))
                .thenExecute(() -> {
                    t.assertTrue(!open(server, level, rest), "the way back is walled up");
                    Runs.toRest(ben, 0);
                    t.assertTrue(ben.getY() < rest.leftBelow(), "a latecomer lands behind the closed room");
                    int before = state.slot();
                    Runs.start(server);
                    t.assertTrue(state.slot() == before + 1 && state.deepest() == -1 && !state.isClosed(0), "a new run");
                    t.assertTrue(Runs.plan(server).seed() != plan.seed(), "with another seed");
                    t.assertTrue(Descent.slotAt(ann.blockPosition().getX()) == state.slot(), "and everyone is in it");
                    players.forEach(server.getPlayerList()::remove);
                })
                .thenSucceed();
    }

    private static boolean at(MinecraftServer server, ServerPlayer p, int x, int y, int z) {
        return p.position().distanceTo(Runs.at(server, x, y, z)) < 2;
    }

    private static boolean open(MinecraftServer server, ServerLevel level, RestRoom rest) {
        return level.getBlockState(Runs.block(server, RestRoom.X1 + 2, rest.floor(), RestRoom.MID_Z)).isAir();
    }

    private static void blocksFollowThePlan(GameTestHelper t, MinecraftServer server, ServerLevel level, RunPlan plan) {
        int cx = 4;
        int cz = 2;
        byte[] column = plan.column(cx, cz);
        int wrong = 0;
        BlockPos corner = Runs.block(server, cx * 16, 0, cz * 16);
        for (int y = Descent.MIN_Y; y < Descent.MAX_Y; y++) {
            for (int i = 0; i < 256; i++) {
                Mat mat = RunPlan.read(column, i & 15, y, i >> 4);
                wrong += level.getBlockState(corner.offset(i & 15, y, i >> 4)) == WorldBlocks.state(mat) ? 0 : 1;
            }
        }
        t.assertValueEqual(wrong, 0, "blocks that differ from the plan");
        for (int layer = 0; layer < Descent.LAYERS; layer++) {
            for (Spot p : plan.layer(layer).portals()) {
                t.assertTrue(level.getBlockState(Runs.block(server, p.x(), p.y() - 1, p.z())) == WorldBlocks.state(Mat.PORTAL),
                        "portal of layer " + layer);
            }
        }
        Vec3 outside = Runs.at(server, Descent.WIDTH + 40, 0, 8);
        t.assertTrue(level.getBlockState(BlockPos.containing(outside)).isAir(), "nothing between two runs");
    }
}
