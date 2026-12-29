package dev.arcana.world;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.world.command.DescentCommands;
import dev.arcana.world.gen.DescentGenerator;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.registry.WorldComponents;
import dev.arcana.world.registry.WorldEntities;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.rest.Hearts;
import dev.arcana.world.run.Runs;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The descent: layers of caves and the rest rooms between them. */
public class ArcanaWorld implements ModInitializer {
    public static final String MOD_ID = "arcana_world";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Every run is in this one dimension, side by side (engine/Descent). */
    public static final ResourceKey<Level> DESCENT = ResourceKey.create(Registries.DIMENSION, id("descent"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        WorldBlocks.init();
        WorldComponents.init();
        WorldItems.init();
        WorldEntities.init();
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("descent"), DescentGenerator.CODEC);
        Runs.init();
        Hearts.init();
        // Perk rerolls cost gold, like everything in a rest room.
        PerkAltars.payWith((player, price) -> price <= Integer.MAX_VALUE && Gold.spend(player, (int) price));
        DescentCommands.init();
        LOGGER.info("Arcana: World loaded");
    }
}
