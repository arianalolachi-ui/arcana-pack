package dev.arcana.world.network;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.run.Fallen;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: "New run" was pressed at the end of one. The server decides ({@link Fallen#askForNewRun}). */
public record NewRunPayload() implements CustomPacketPayload {

    public static final Type<NewRunPayload> TYPE = new Type<>(ArcanaWorld.id("new_run"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NewRunPayload> CODEC = StreamCodec.unit(new NewRunPayload());

    @Override
    public Type<NewRunPayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> Fallen.askForNewRun(context.player()));
    }
}
