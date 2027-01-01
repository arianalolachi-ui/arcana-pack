package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.rules.Shake;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server to client: shake the picture ({@link Shake}). Only for what isn't an explosion of the game: those shake by themselves
 * (client/ScreenShake).
 */
public record ShakePayload(float strength) implements CustomPacketPayload {

    public static final Type<ShakePayload> TYPE = new Type<>(ArcanaStaves.id("shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, ShakePayload::strength, ShakePayload::new);

    @Override
    public Type<ShakePayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    public static void send(ServerPlayer player, double strength) {
        if (strength > 0.0 && ServerPlayNetworking.canSend(player, TYPE)) {
            ServerPlayNetworking.send(player, new ShakePayload((float) strength));
        }
    }
}
