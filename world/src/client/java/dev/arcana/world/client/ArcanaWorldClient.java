package dev.arcana.world.client;

import dev.arcana.world.registry.WorldEntities;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class ArcanaWorldClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, WorldEntities.PICKUP, PickupRenderer::new);
    }
}
