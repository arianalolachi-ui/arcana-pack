package dev.arcana.bestiary;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.health.PlayerHealth;
import dev.arcana.bestiary.registry.BestiaryParticles;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Enemies (rules only so far, engine/) and player health (health/). */
public class ArcanaBestiary implements ModInitializer {
    public static final String MOD_ID = "arcana_bestiary";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        BestiaryParticles.init();
        PlayerHealth.init();
        Shots.init();
        LOGGER.info("Arcana: Bestiary loaded");
    }
}
