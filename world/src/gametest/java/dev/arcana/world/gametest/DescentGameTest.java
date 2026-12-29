package dev.arcana.world.gametest;

import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.rest.Hearts;
import dev.arcana.world.rest.RestRooms;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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

    @GameTest(maxTicks = 6000)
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
                    BlockPos altar = RestRooms.altar(server, rest);
                    t.assertTrue(level.getBlockState(altar).is(PerkBlocks.PERK_ALTAR), "the perk altar");
                    t.assertValueEqual(PerkAltars.perksAt(level, altar).size(), 3, "perks on it");
                    t.assertValueEqual(PerkAltars.reroll(ann, altar.relative(Direction.SOUTH, RestRoom.REROLL_Z - RestRoom.MID_Z)),
                            3, "perks the stone beside it rerolls");
                    t.assertValueEqual(RestRooms.pickups(server, level, rest).size(), 2, "heart and font");
                    ann.setHealth(30);
                    empty(ann);
                    // A test player keeps no chunks awake, and the finds only work in chunks that are.
                    BlockPos heart = Runs.block(server, RestRoom.HEART_X, rest.floor(), RestRoom.MID_Z);
                    for (int cx = -1; cx <= 1; cx++) {
                        for (int cz = -1; cz <= 1; cz++) {
                            level.setChunkForced((heart.getX() >> 4) + cx, (heart.getZ() >> 4) + cz, true);
                        }
                    }
                    Runs.move(ann, RestRoom.HEART_X, rest.floor(), RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(level.isPositionEntityTicking(ann.blockPosition()), "the rest room is awake"))
                .thenWaitUntil(() -> t.assertValueEqual(ann.getHealth(), (float) (100 + Hearts.EXTRA_HEALTH), "health after the heart"))
                .thenExecute(() -> Runs.move(ann, RestRoom.REFRESH_X, rest.floor(), RestRoom.MID_Z))
                .thenWaitUntil(() -> t.assertValueEqual(mana(ann), StaffData.FULL, "mana after the font"))
                .thenExecute(() -> {
                    ann.setHealth(30);
                    Runs.move(ann, RestRoom.HEART_X, rest.floor(), RestRoom.MID_Z);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertValueEqual(ann.getHealth(), 30.0F, "the heart works once for each player");
                    t.assertTrue(RestRooms.pickups(server, level, rest).stream().noneMatch(p -> p.isGoneFor(ben)),
                            "Ben's are still there");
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
                    t.assertTrue(RestRooms.pickups(server, level, rest).isEmpty()
                            && PerkAltars.perksAt(level, RestRooms.altar(server, rest)).isEmpty(), "and what was left is gone");
                    Runs.toRest(ben, 0);
                    t.assertTrue(ben.getY() < rest.leftBelow(), "a latecomer lands behind the closed room");
                    int before = state.slot();
                    Runs.start(server);
                    t.assertTrue(state.slot() == before + 1 && state.deepest() == -1 && !state.isClosed(0), "a new run");
                    t.assertTrue(Runs.plan(server).seed() != plan.seed(), "with another seed");
                    t.assertValueEqual(ann.getMaxHealth(), 100.0F, "without the last run's hearts");
                    t.assertTrue(Descent.slotAt(ann.blockPosition().getX()) == state.slot(), "and everyone is in it");
                    players.forEach(server.getPlayerList()::remove);
                })
                .thenSucceed();
    }

    private static void empty(ServerPlayer p) {
        ItemStack staff = p.getInventory().getItem(0);
        staff.set(ModComponents.STAFF_DATA, staff.get(ModComponents.STAFF_DATA).withMana(1, p.level().getGameTime()));
    }

    private static double mana(ServerPlayer p) {
        return p.getInventory().getItem(0).get(ModComponents.STAFF_DATA).mana();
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
