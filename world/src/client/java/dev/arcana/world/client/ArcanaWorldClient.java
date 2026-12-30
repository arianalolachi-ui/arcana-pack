package dev.arcana.world.client;

import dev.arcana.world.registry.WorldEntities;
import dev.arcana.staves.client.StaffScreen;
import dev.arcana.world.rest.StaffEditing;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.network.chat.Component;

public class ArcanaWorldClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, WorldEntities.PICKUP, PickupRenderer::new);
        RunOverScreen.register();
        // Staves are changed in rest rooms only. This runs after the staves mod's own tick, so the screen never shows.
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.gui.screen() instanceof StaffScreen && !StaffEditing.allowed(mc.player)) {
                mc.gui.setScreen(null);
                mc.player.sendOverlayMessage(Component.literal("You can only change a staff's spells in a rest room."));
            }
        });
    }
}
