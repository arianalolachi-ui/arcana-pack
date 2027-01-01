package dev.arcana.bestiary.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;

/** Players for tests. They leave when their test is over, however it ends: enemies of later tests would go after them. */
final class TestPlayers {

    private TestPlayers() {
    }

    /** A real player in survival who joins the server like any other, only without anyone at the other end. */
    static ServerPlayer join(GameTestHelper t, Vec3 where) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(where);
        player.snapTo(at.x, at.y, at.z);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        whenOver(t, () -> leave(t, player));
        return player;
    }

    private static void whenOver(GameTestHelper t, Runnable then) {
        GameTestInfo test;
        try {
            Field info = GameTestHelper.class.getDeclaredField("testInfo"); // nothing public leads there
            info.setAccessible(true);
            test = (GameTestInfo) info.get(t);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        test.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                then.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                then.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {
            }
        });
    }

    static void leave(GameTestHelper t, ServerPlayer player) {
        PlayerList all = t.getLevel().getServer().getPlayerList();
        if (all.getPlayers().contains(player)) { // not gone already
            all.remove(player);
        }
    }
}
