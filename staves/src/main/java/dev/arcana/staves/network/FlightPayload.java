package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: how many seconds of levitation this player has left, by the server's count (rules/Levitation). */
public record FlightPayload(float secondsLeft) implements CustomPacketPayload {

    public static final Type<FlightPayload> TYPE = new Type<>(ArcanaStaves.id("flight"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlightPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, FlightPayload::secondsLeft, FlightPayload::new);

    @Override
    public Type<FlightPayload> type() {
        return TYPE;
    }

    /** Registers the payload type (both sides need it). Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }
}
