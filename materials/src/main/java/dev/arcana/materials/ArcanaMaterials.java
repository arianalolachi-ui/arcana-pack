package dev.arcana.materials;

import dev.arcana.materials.command.ArcanaCommands;
import dev.arcana.materials.compat.StavesHooks;
import dev.arcana.materials.flask.Flasks;
import dev.arcana.materials.network.ClientFpsPayload;
import dev.arcana.materials.network.SimHudPayload;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.Simulations;
import dev.arcana.materials.world.StainEffects;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArcanaMaterials implements ModInitializer {
    public static final String MOD_ID = "arcana_materials";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.init();
        SimHudPayload.init();
        ClientFpsPayload.init();
        Simulations.init();
        StainEffects.init();
        Bleeding.init();
        Flasks.init();
        ArcanaCommands.init();
        if (FabricLoader.getInstance().isModLoaded("arcana_staves")) {
            StavesHooks.init();
        }
        LOGGER.info("Arcana: Materials loaded");
    }
}
