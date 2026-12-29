package dev.arcana.world.rest;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.perks.altar.PerkAltars;
import net.minecraft.server.level.ServerPlayer;

/** Paying for things with the gold that enemies drop. */
public final class Purse {

    private Purse() {
    }

    /** Takes the price from the player; false, and nothing taken, if they can't pay. */
    public static boolean pay(ServerPlayer player, int price) {
        return Gold.spend(player, price);
    }

    /** Perk rerolls cost gold too. */
    public static void init() {
        PerkAltars.payWith((player, price) -> price <= Integer.MAX_VALUE && pay(player, (int) price));
    }
}
