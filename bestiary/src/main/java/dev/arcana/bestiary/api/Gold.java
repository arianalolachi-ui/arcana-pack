package dev.arcana.bestiary.api;

import com.mojang.serialization.Codec;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.GoldRules;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Each player's gold, for whatever sells something (shops, perk rerolls). It is saved with the player and outlives
 * death. Only the server changes it; {@link #get} also works on the client, for the player at that screen.
 */
public final class Gold {

    private static final AttachmentType<Integer> PURSE = AttachmentRegistry.create(ArcanaBestiary.id("gold"),
            builder -> builder.persistent(Codec.INT).copyOnDeath()
                    .syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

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
    }

    public static int get(Player player) {
        return player.getAttachedOrElse(PURSE, 0);
    }

    /** Gives a player gold. The amount can't be negative. */
    public static void add(ServerPlayer player, int amount) {
        player.setAttached(PURSE, GoldRules.add(get(player), amount));
    }

    /** Takes the price if the player has that much. Returns false, and takes nothing, if not. */
    public static boolean spend(ServerPlayer player, int price) {
        int purse = get(player);
        if (!GoldRules.canPay(purse, price)) {
            return false;
        }
        player.setAttached(PURSE, purse - price);
        return true;
    }
}
