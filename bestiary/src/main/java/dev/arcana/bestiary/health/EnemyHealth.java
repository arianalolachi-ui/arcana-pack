package dev.arcana.bestiary.health;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.engine.Toughness.Whose;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The host's two settings for how much health the enemies and the bosses of this world have ({@link Toughness}): saved with it,
 * and shown to all.
 */
public final class EnemyHealth extends SavedData {

    /** To a client: what they are, and whether this player may change it. */
    public record Shown(int enemies, int bosses, boolean mayChange) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(ArcanaBestiary.id("enemy_health"));
        static final StreamCodec<RegistryFriendlyByteBuf, Shown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Shown::enemies, ByteBufCodecs.VAR_INT, Shown::bosses, ByteBufCodecs.BOOL, Shown::mayChange, Shown::new);

        public int of(Whose whose) {
            return whose == Whose.BOSSES ? bosses : enemies;
        }

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    /** From a client: change one of the two to this, or just ask with {@link #ASK}. */
    public record Wanted(boolean bosses, int quarters) implements CustomPacketPayload {
        public static final int ASK = 0;
        public static final Type<Wanted> TYPE = new Type<>(ArcanaBestiary.id("want_enemy_health"));
        static final StreamCodec<RegistryFriendlyByteBuf, Wanted> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, Wanted::bosses, ByteBufCodecs.VAR_INT, Wanted::quarters, Wanted::new);

        public static Wanted ask() {
            return new Wanted(false, ASK);
        }

        @Override
        public Type<Wanted> type() {
            return TYPE;
        }
    }

    public static final Codec<EnemyHealth> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("enemies", Toughness.NORMAL).forGetter(h -> h.enemies),
            Codec.INT.optionalFieldOf("bosses", Toughness.NORMAL).forGetter(h -> h.bosses)).apply(i, EnemyHealth::new));
    private static final SavedDataType<EnemyHealth> TYPE = new SavedDataType<>(ArcanaBestiary.id("enemy_health"),
            () -> new EnemyHealth(Toughness.NORMAL, Toughness.NORMAL), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private int enemies;
    private int bosses;

    private EnemyHealth(int enemies, int bosses) {
        this.enemies = Toughness.clamp(enemies);
        this.bosses = Toughness.clamp(bosses);
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Shown.TYPE, Shown.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Wanted.TYPE, Wanted.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Wanted.TYPE, (payload, context) ->
                wants(context.player(), payload.bosses() ? Whose.BOSSES : Whose.ENEMIES, payload.quarters()));
        ServerPlayerEvents.JOIN.register(EnemyHealth::show);
    }

    public int quarters(Whose whose) {
        return whose == Whose.BOSSES ? bosses : enemies;
    }

    private static EnemyHealth of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public static int get(MinecraftServer server, Whose whose) {
        return of(server).quarters(whose);
    }

    /** From now on, for those already there too. Whether someone may do this is up to the caller. */
    public static void set(MinecraftServer server, Whose whose, int quarters) {
        EnemyHealth here = of(server);
        int now = Toughness.clamp(quarters);
        if (now != here.quarters(whose)) {
            if (whose == Whose.BOSSES) {
                here.bosses = now;
            } else {
                here.enemies = now;
            }
            here.setDirty();
            server.getPlayerList().broadcastSystemMessage(Component.literal(whose.who() + " now have " + Toughness.label(now) + " health."), false);
        }
        server.getPlayerList().getPlayers().forEach(EnemyHealth::show);
    }

    /** The owner of an opened world, whether cheats are on or not, and nobody else there. On a server, its operators. */
    public static boolean mayChange(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return server.isDedicatedServer() ? server.getPlayerList().isOp(player.nameAndId()) : server.isSingleplayerOwner(player.nameAndId());
    }

    /** What a player's client asks for. */
    public static void wants(ServerPlayer player, Whose whose, int quarters) {
        if (quarters != Wanted.ASK && mayChange(player)) {
            set(player.level().getServer(), whose, quarters);
        } else {
            show(player); // also sets a client right that thought it could
        }
    }

    private static void show(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, Shown.TYPE)) {
            EnemyHealth here = of(player.level().getServer());
            ServerPlayNetworking.send(player, new Shown(here.enemies, here.bosses, mayChange(player)));
        }
    }
}
