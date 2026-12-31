package dev.arcana.materials.client;

import dev.arcana.materials.flask.FlaskItem;
import dev.arcana.materials.flask.SprayPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The attack button with a flask in the hand sprays, for as long as it is held, and hits nothing. */
final class FlaskControls {

    private FlaskControls() {
    }

    static void init() {
        ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> holdsFlask(player));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.options.keyAttack.isDown() && mc.gui.screen() == null && holdsFlask(mc.player)) {
                ClientPlayNetworking.send(new SprayPayload());
            }
        });
    }

    private static boolean holdsFlask(LocalPlayer player) {
        return player != null && !player.isSpectator() && !player.isUsingItem() && player.getMainHandItem().getItem() instanceof FlaskItem;
    }
}
