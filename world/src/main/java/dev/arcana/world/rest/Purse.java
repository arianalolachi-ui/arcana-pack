package dev.arcana.world.rest;

import net.minecraft.server.level.ServerPlayer;

/** The players' gold. The bestiary mod will drop it; until then there is none and everything is free, like rerolls. */
public final class Purse {

    /** Set this once gold exists. */
    public static final boolean HAS_GOLD = false;

    private Purse() {
    }

    /** Takes the price from the player; false, and nothing taken, if they can't pay. */
    public static boolean pay(ServerPlayer player, int price) {
        return !HAS_GOLD || price == 0;
    }
}
