package dev.arcana.bestiary.api;

import com.mojang.serialization.Codec;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.SharedPurse;
import dev.arcana.bestiary.gold.PurseData;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.function.Consumer;

/**
 * The gold of everybody in this world: one purse, whoever picked it up (decided by the user, 2026-12-30). For whatever sells
 * something (shops, perk rerolls). It is saved with the world, and no player's coming, going or dying changes it. Only the
 * server changes it; {@link #get} also works on the client, for the player at that screen.
 */
public final class Gold {

    /** What each player's client shows: a copy of the shared purse. */
    private static final AttachmentType<Integer> SHOWN = AttachmentRegistry.create(ArcanaBestiary.id("shared_gold"),
            builder -> builder.copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** The purse each player had for themselves until 2026-12-30. Only read, once, to add them together. */
    private static final AttachmentType<Integer> OLD = AttachmentRegistry.create(ArcanaBestiary.id("gold"),
            builder -> builder.persistent(Codec.INT).copyOnDeath());

    private static GoldHooks hooks = new GoldHooks() {
    };

    private Gold() {
    }

    public static GoldHooks hooks() {
        return hooks;
    }

    /** Changes the rules of gold. For one mod, while the game starts. */
    public static void setHooks(GoldHooks changed) {
        hooks = changed;
    }

    /** Registers it. Called once by the mod itself. */
    public static void init() {
        ServerPlayerEvents.JOIN.register(player -> {
            Integer old = player.removeAttached(OLD);
            if (old != null) {
                change(player.level().getServer(), purse -> purse.adopt(old));
            }
            player.setAttached(SHOWN, get(player));
        });
    }

    /** What is in the purse. The same for every player. */
    public static int get(Player player) {
        return player instanceof ServerPlayer known ? get(known.level().getServer()) : player.getAttachedOrElse(SHOWN, 0);
    }

    public static int get(MinecraftServer server) {
        return PurseData.of(server).purse().gold();
    }

    /** A player puts gold into the purse. The amount can't be negative. */
    public static void add(ServerPlayer player, int amount) {
        change(player.level().getServer(), purse -> purse.add(amount));
    }

    /** A player pays from the purse, if there is that much in it. Returns false, and takes nothing, if not. */
    public static boolean spend(ServerPlayer player, int price) {
        MinecraftServer server = player.level().getServer();
        boolean[] paid = new boolean[1];
        change(server, purse -> paid[0] = purse.spend(price));
        return paid[0];
    }

    /** Empties the purse, once, for a new run. */
    public static void clear(MinecraftServer server) {
        change(server, SharedPurse::empty);
    }

    private static void change(MinecraftServer server, Consumer<SharedPurse> how) {
        PurseData data = PurseData.of(server);
        int before = data.purse().gold();
        how.accept(data.purse());
        data.setDirty();
        int now = data.purse().gold();
        if (now != before) {
            server.getPlayerList().getPlayers().forEach(p -> p.setAttached(SHOWN, now));
        }
    }
}
