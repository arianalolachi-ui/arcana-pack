package dev.arcana.materials.network;

import dev.arcana.materials.ArcanaMaterials;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the simulation's numbers over the last second, for players who have the readout on
 * ({@code /arcana sim hud}). {@code on = false} hides it.
 *
 * @param status what the simulation is doing right now, in words
 */
public record SimHudPayload(boolean on, String status, float simMs, float simMaxMs, float worldMs, float worldMaxMs,
                            float tickMs, float tickMaxMs, float budgetMs, float scale, float speed, int cells,
                            int writes, int writeCap, int awakeSections, int trackedSections, int sectionsSent,
                            int packets, int cellsSent) implements CustomPacketPayload {

    public static final Type<SimHudPayload> TYPE = new Type<>(ArcanaMaterials.id("sim_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SimHudPayload> CODEC =
            StreamCodec.ofMember(SimHudPayload::write, SimHudPayload::read);

    public static SimHudPayload off() {
        return new SimHudPayload(false, "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(on);
        buf.writeUtf(status);
        for (float f : new float[]{simMs, simMaxMs, worldMs, worldMaxMs, tickMs, tickMaxMs, budgetMs, scale, speed}) {
            buf.writeFloat(f);
        }
        for (int i : new int[]{cells, writes, writeCap, awakeSections, trackedSections, sectionsSent, packets, cellsSent}) {
            buf.writeVarInt(i);
        }
    }

    private static SimHudPayload read(RegistryFriendlyByteBuf buf) {
        return new SimHudPayload(buf.readBoolean(), buf.readUtf(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public Type<SimHudPayload> type() {
        return TYPE;
    }

    /** Registers the payload type (both sides need it). Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }
}
