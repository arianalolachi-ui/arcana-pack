package dev.arcana.materials.network;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.world.Simulations;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server, once a second while the readout is on: this client's frame rate, so a test box run can report it
 * next to the server's numbers.
 */
public record ClientFpsPayload(int fps) implements CustomPacketPayload {
    public static final Type<ClientFpsPayload> TYPE = new Type<>(ArcanaMaterials.id("client_fps"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClientFpsPayload> CODEC = StreamCodec.ofMember(
            (payload, buf) -> buf.writeVarInt(payload.fps), buf -> new ClientFpsPayload(buf.readVarInt()));

    @Override
    public Type<ClientFpsPayload> type() {
        return TYPE;
    }

    /** Registers the payload type and its handler. Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE,
                (payload, context) -> Simulations.clientFps(context.player(), payload.fps));
    }
}
