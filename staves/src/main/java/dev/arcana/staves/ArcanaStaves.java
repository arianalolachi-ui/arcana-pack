package dev.arcana.staves;

import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.command.StaffCommands;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier; // checked against the 26.3 jar
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ArcanaStaves implements ModInitializer {
    public static final String MOD_ID = "arcana_staves";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModComponents.init();
        ModItems.init();
        StaffCommands.init();
        CastManager.init();
        LOGGER.info("Arcana: Staves loaded");
    }
}
