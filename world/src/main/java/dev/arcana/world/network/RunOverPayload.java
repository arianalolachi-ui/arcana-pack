package dev.arcana.world.network;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Tally;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server to client: whether the run is over, whether it was won, and what it came to. It is repeated while the run is over, so whoever joins
 * then sees the screen too, and sent once when a new run takes the screen away.
 */
public record RunOverPayload(boolean over, boolean won, Tally tally) implements CustomPacketPayload {

    public static final Type<RunOverPayload> TYPE = new Type<>(ArcanaWorld.id("run_over"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Tally> TALLY = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Tally::ticks, ByteBufCodecs.VAR_INT, Tally::kills,
            ByteBufCodecs.INT, Tally::lowest, ByteBufCodecs.VAR_INT, Tally::gold, Tally::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, RunOverPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RunOverPayload::over, ByteBufCodecs.BOOL, RunOverPayload::won, TALLY, RunOverPayload::tally, RunOverPayload::new);

    @Override
    public Type<RunOverPayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    public static void send(ServerPlayer player, boolean over, boolean won, Tally tally) {
        if (ServerPlayNetworking.canSend(player, TYPE)) {
            ServerPlayNetworking.send(player, new RunOverPayload(over, won, tally));
        }
    }
}
