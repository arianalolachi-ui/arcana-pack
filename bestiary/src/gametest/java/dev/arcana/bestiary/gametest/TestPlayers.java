package dev.arcana.bestiary.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Players for tests. */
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
        return player;
    }

    static void leave(GameTestHelper t, ServerPlayer player) {
        t.getLevel().getServer().getPlayerList().remove(player);
    }
}
