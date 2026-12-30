package dev.arcana.world;

import dev.arcana.staves.cast.BoltPath;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.world.command.DescentCommands;
import dev.arcana.world.gen.DescentGenerator;
import dev.arcana.world.network.NewRunPayload;
import dev.arcana.world.network.RunOverPayload;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.registry.WorldEntities;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.rest.Hearts;
import dev.arcana.world.rest.Pickup;
import dev.arcana.world.run.Fallen;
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
        WorldItems.init();
        WorldEntities.init();
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("descent"), DescentGenerator.CODEC);
        // Spells that seek staffs find these too.
        BoltPath.STAFFS.add(e -> e instanceof Pickup p && p.stack().getItem() instanceof StaffItem);
        RunOverPayload.init();
        NewRunPayload.init();
        EnemyHooks.addStaffPlace(Pickup::snatch);
        Runs.init();
        Fallen.init();
        Hearts.init();
        // Staffs take only spells their owner has found or bought. In other dimensions, where we test, any.
        SpellStock.ownedOnly(player -> player.level().dimension().equals(DESCENT));
        DescentCommands.init();
        LOGGER.info("Arcana: World loaded");
    }
}
