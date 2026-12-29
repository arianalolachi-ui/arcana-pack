package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Server to client: "this player is kicking", so everyone else sees the leg (client/KickAnimation). */
public record KickAnimPayload(int entityId) implements CustomPacketPayload {

    private static final double RANGE_SQR = 64.0 * 64.0;

    public static final Type<KickAnimPayload> TYPE = new Type<>(ArcanaStaves.id("kick_anim"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KickAnimPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, KickAnimPayload::entityId, KickAnimPayload::new);

    @Override
    public Type<KickAnimPayload> type() {
        return TYPE;
    }

    /** Registers the payload type (both sides need it). Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    /** Tells everyone near the kicker, except the kicker, whose own client has already started the animation. */
    public static void send(ServerPlayer kicker) {
        KickAnimPayload payload = new KickAnimPayload(kicker.getId());
        for (ServerPlayer player : kicker.level().players()) {
            if (player != kicker && player.position().distanceToSqr(kicker.position()) <= RANGE_SQR) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }
}
