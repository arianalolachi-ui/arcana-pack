package dev.arcana.gamecheck;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A second player for co-op scenarios: in the game for everyone, with no client behind them. */
final class Friend {

    private static final Set<UUID> FRIENDS = new HashSet<>();

    private Friend() {
    }

    /** Says for them that they have arrived where they are, as a client would. Until then nothing can hurt them. */
    static void arrive(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (FRIENDS.contains(player.getUUID())) {
                player.hasChangedDimension();
            }
        }
    }

    static void join(MinecraftServer server, String name) {
        ServerPlayer first = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = first.level();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer friend = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        FRIENDS.add(friend.getUUID());
        server.getPlayerList().placeNewPlayer(connection, friend, cookie);
        friend.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        friend.setGameMode(GameType.SURVIVAL);
        friend.teleportTo(level, first.getX() + 1.5, first.getY(), first.getZ() + 1, Set.of(), first.getYRot(), 0, true);
    }
}
