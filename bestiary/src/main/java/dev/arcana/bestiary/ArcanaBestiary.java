package dev.arcana.bestiary;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.command.BestiaryCommands;
import dev.arcana.bestiary.compat.StavesHooks;
import dev.arcana.bestiary.entity.Risen;
import dev.arcana.bestiary.health.EnemyHealth;
import dev.arcana.bestiary.health.PlayerHealth;
import dev.arcana.bestiary.health.PlayerShape;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.bestiary.registry.BestiaryParticles;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Enemies (rules in engine/, bodies in entity/, shots in combat/) and player health (health/). */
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
        PlayerShape.init();
        Shots.init();
        Gold.init();
        EnemyHealth.init();
        BestiaryEntities.init();
        Risen.init();
        BestiaryCommands.init();
        if (FabricLoader.getInstance().isModLoaded("arcana_staves")) {
            StavesHooks.init();
        }
        LOGGER.info("Arcana: Bestiary loaded");
    }
}
