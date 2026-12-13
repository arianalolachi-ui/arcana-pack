package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client: "a lightning bolt moved from here to there this tick" (or, with {@code impact}, "it hit here").
 * Each client draws the jagged streak itself (client/SparkArcs). One small packet per bolt per tick, in place of the
 * dozen or more particle packets a drawn streak would need.
 */
public record SparkArcPayload(float fx, float fy, float fz, float tx, float ty, float tz, boolean impact)
        implements CustomPacketPayload {

    /** Players farther than this from the bolt don't get it. */
    private static final double RANGE_SQR = 64.0 * 64.0;

    public static final Type<SparkArcPayload> TYPE = new Type<>(ArcanaStaves.id("spark_arc"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SparkArcPayload> CODEC =
            StreamCodec.ofMember(SparkArcPayload::write, SparkArcPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeFloat(fx);
        buf.writeFloat(fy);
        buf.writeFloat(fz);
        buf.writeFloat(tx);
        buf.writeFloat(ty);
        buf.writeFloat(tz);
        buf.writeBoolean(impact);
    }

    private static SparkArcPayload read(RegistryFriendlyByteBuf buf) {
        return new SparkArcPayload(buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readBoolean());
    }

    @Override
    public Type<SparkArcPayload> type() {
        return TYPE;
    }

    /** Registers the payload type (both sides need it). Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    /** Sends one streak (or an impact) to every player in range. */
    public static void send(ServerLevel level, Vec3 from, Vec3 to, boolean impact) {
        SparkArcPayload payload = new SparkArcPayload((float) from.x, (float) from.y, (float) from.z,
                (float) to.x, (float) to.y, (float) to.z, impact);
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(to) <= RANGE_SQR) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }
}
