package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.rules.PickUp;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.item.ItemEntity;

/** Client to server: "I take this item from the ground" (client/PickUpControls). The server decides (rules/PickUp). */
public record PickUpPayload(int entityId) implements CustomPacketPayload {

    public static final Type<PickUpPayload> TYPE = new Type<>(ArcanaStaves.id("pick_up"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickUpPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, PickUpPayload::entityId, PickUpPayload::new);

    @Override
    public Type<PickUpPayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.entityId()) instanceof ItemEntity item) {
                PickUp.take(context.player(), item);
            }
        });
    }
}
