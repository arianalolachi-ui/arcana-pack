package dev.arcana.staves.rules;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

/** A line across the middle of the screen, for the few things that matter to everybody. */
public final class BigMessage {

    private BigMessage() {
    }

    public static void show(Collection<ServerPlayer> to, String line) {
        for (ServerPlayer player : to) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            // The smaller of the game's two sizes: the longest line doesn't fit in the other.
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(line)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        }
    }
}
