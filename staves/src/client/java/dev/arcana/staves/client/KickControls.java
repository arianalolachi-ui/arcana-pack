package dev.arcana.staves.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.arcana.staves.network.KickPayload;
import dev.arcana.staves.rules.Kick;
import dev.arcana.staves.rules.NoHandDigging;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;

/**
 * Two ways to kick (rules/Kick): the kick key (F, as in Noita; rebindable under Controls, "Arcana"), which works with
 * anything in hand, and left click where Minecraft would hit or dig, with anything but a staff in hand
 * (client/mixin/MinecraftStaffControlsMixin asks {@link #replacesPunch} and {@link #replacesDigging}).
 *
 * <p>F is also Minecraft's "swap item with off-hand". While both sit on the same key the kick wins; giving either
 * one its own key brings the swap back.
 */
public final class KickControls {

    private static KeyMapping key;
    private static long lastKick = Long.MIN_VALUE / 2;

    private KickControls() {
    }

    public static void init(KeyMapping.Category category) {
        key = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.arcana_staves.kick", InputConstants.KEY_F, category));
        // Start of the tick: before Minecraft reads its own keys, so the off-hand swap never sees a shared press.
        ClientTickEvents.START_CLIENT_TICK.register(KickControls::tick);
    }

    private static void tick(Minecraft mc) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        if (!key.isUnbound() && key.same(mc.options.keySwapOffhand)) {
            while (mc.options.keySwapOffhand.consumeClick()) {
                // the kick owns this key
            }
        }
        if (pressed && mc.gui.screen() == null) {
            kick(mc);
        }
    }

    /** Asks the server for a kick and starts our own leg at once. Presses during the cooldown do nothing. */
    public static void kick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.isSpectator() || !mc.player.isAlive()) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now >= lastKick && now - lastKick < Kick.COOLDOWN) {
            return;
        }
        lastKick = now;
        KickAnimation.start(mc.player.getId());
        ClientPlayNetworking.send(KickPayload.INSTANCE);
    }

    /** Left click kicks. A Creative builder kicks only with an empty hand, and still breaks blocks with it. */
    public static boolean replacesPunch(Minecraft mc) {
        if (mc.player == null || !NoHandDigging.cannotHit(mc.player)) {
            return false;
        }
        boolean atBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        return NoHandDigging.cannotDig(mc.player) || !atBlock;
    }

    /** Holding left click digs nothing. */
    public static boolean replacesDigging(Minecraft mc) {
        return mc.player != null && NoHandDigging.cannotDig(mc.player);
    }
}
