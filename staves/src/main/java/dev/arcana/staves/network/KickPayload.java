package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.rules.Kick;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "I kick" (client/KickControls). The server checks the cooldown and decides what is hit. */
public record KickPayload() implements CustomPacketPayload {

    public static final KickPayload INSTANCE = new KickPayload();
    public static final Type<KickPayload> TYPE = new Type<>(ArcanaStaves.id("kick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KickPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<KickPayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> Kick.start(context.player()));
    }
}
