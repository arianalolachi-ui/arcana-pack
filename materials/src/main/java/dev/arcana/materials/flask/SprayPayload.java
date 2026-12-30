package dev.arcana.materials.flask;

import dev.arcana.materials.ArcanaMaterials;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server, every tick the attack button is held with a flask in the hand. The server decides what comes out. */
public record SprayPayload() implements CustomPacketPayload {
    public static final Type<SprayPayload> TYPE = new Type<>(ArcanaMaterials.id("spray"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SprayPayload> CODEC = StreamCodec.unit(new SprayPayload());

    @Override
    public Type<SprayPayload> type() {
        return TYPE;
    }

    static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> Flasks.spray(context.player()));
    }
}
