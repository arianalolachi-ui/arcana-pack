package dev.arcana.materials.client;

import net.fabricmc.api.ClientModInitializer;

public class ArcanaMaterialsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SimHud.init(); // the numbers behind /arcana sim hud, top left
    }
}
