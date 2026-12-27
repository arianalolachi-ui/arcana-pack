package dev.arcana.bestiary;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Enemies and player health rules. Empty so far: this is the mod's skeleton. */
public class ArcanaBestiary implements ModInitializer {
    public static final String MOD_ID = "arcana_bestiary";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Arcana: Bestiary loaded");
    }
}
