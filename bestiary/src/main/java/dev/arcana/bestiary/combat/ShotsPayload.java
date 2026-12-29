package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.EnemyShot;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Server to client, once a tick while there are any: every enemy shot near the player. One not listed is gone. */
public record ShotsPayload(List<Seen> shots) implements CustomPacketPayload {

    /** Shots farther than this from a player are not sent. */
    static final double RANGE_SQR = 64.0 * 64.0;

    public record Seen(int id, EnemyShot kind, Vec3 pos) {
    }

    public static final Type<ShotsPayload> TYPE = new Type<>(ArcanaBestiary.id("shots"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ShotsPayload> CODEC =
            StreamCodec.ofMember(ShotsPayload::write, ShotsPayload::read);
    private static final EnemyShot[] KINDS = EnemyShot.values();

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(shots.size());
        for (Seen s : shots) {
            buf.writeVarInt(s.id);
            buf.writeByte(s.kind.ordinal());
            buf.writeFloat((float) s.pos.x);
            buf.writeFloat((float) s.pos.y);
            buf.writeFloat((float) s.pos.z);
        }
    }

    private static ShotsPayload read(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > Shots.MAX_SHOTS) {
            throw new IllegalArgumentException("bad number of shots: " + n);
        }
        List<Seen> shots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            shots.add(new Seen(buf.readVarInt(), KINDS[Math.floorMod(buf.readByte(), KINDS.length)],
                    new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat())));
        }
        return new ShotsPayload(shots);
    }

    @Override
    public Type<ShotsPayload> type() {
        return TYPE;
    }

    /** Registers the payload type (both sides need it). */
    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    static void send(ServerPlayer player, List<Seen> shots) {
        if (ServerPlayNetworking.canSend(player, TYPE)) {
            ServerPlayNetworking.send(player, new ShotsPayload(shots));
        }
    }
}
