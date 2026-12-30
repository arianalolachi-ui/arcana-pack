package dev.arcana.materials.client;

import dev.arcana.materials.flask.Flasks;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class ArcanaMaterialsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SimHud.init(); // the numbers behind /arcana sim hud, top left
        StainHud.init(); // what you are covered in, on the right
        FlaskControls.init();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Flasks.THROWN, ThrownItemRenderer::new);
    }
}
