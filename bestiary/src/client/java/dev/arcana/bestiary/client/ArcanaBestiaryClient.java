package dev.arcana.bestiary.client;

import net.fabricmc.api.ClientModInitializer;

public class ArcanaBestiaryClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HealthHud.init();
        HurtScreen.init();
        ShotParticles.init();
        EnemyRenderers.init();
        DeepwrightRenderer.init();
        GoldHud.init();
        EnemyHealthScreen.register();
    }
}
