package dev.arcana.staves.rules;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Nobody digs by hand and bare hands don't punch, as in Noita: outside Creative no block breaks, whatever you hold,
 * and a left click is a kick ({@link Kick}) instead of a hit, whatever is in the hand. With the game rule of
 * {@link MinecraftFeatures} on, tools mine and hit again, but an empty hand still doesn't.
 *
 * <p>The client already turns the click into a kick (client/KickControls); these events run on both sides, so there is
 * no crack animation, and a client without that code can't dig or punch either.
 */
public final class NoHandDigging {

    private NoHandDigging() {
    }

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, face) ->
                cannotDig(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !cannotDig(player));
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) ->
                cannotHit(player) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    /** Nothing in the main hand (and not a spectator, whose clicks do other things). */
    private static boolean bareHanded(Player player) {
        return !player.isSpectator() && player.getMainHandItem().isEmpty();
    }

    /** Creative builders may still hit with an item. */
    public static boolean cannotHit(Player player) {
        return bareHanded(player) || cannotDig(player);
    }

    /** Creative builders may still break blocks. */
    public static boolean cannotDig(Player player) {
        return !player.isCreative() && !player.isSpectator() && (bareHanded(player) || !MinecraftFeatures.areOn(player));
    }
}
