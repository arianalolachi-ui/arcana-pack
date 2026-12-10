package dev.arcana.staves.client;

import net.fabricmc.api.ClientModInitializer;

public class ArcanaStavesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Phase 2: the spell-arranging screen and a mana bar (HudElementRegistry).
        // Nothing is needed on the client for Phase 1: bolts are drawn with vanilla particles.
    }
}
