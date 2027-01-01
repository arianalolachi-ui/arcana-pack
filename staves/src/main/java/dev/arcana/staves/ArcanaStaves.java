package dev.arcana.staves;

import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.command.StaffCommands;
import dev.arcana.staves.network.SetStaffSpellsPayload;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.Kick;
import dev.arcana.staves.rules.Levitation;
import dev.arcana.staves.rules.MinecraftFeatures;
import dev.arcana.staves.rules.NoBlockDrops;
import dev.arcana.staves.rules.NoHandDigging;
import dev.arcana.staves.rules.NoMinecraftItems;
import dev.arcana.staves.rules.PickUp;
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
        dev.arcana.staves.block.PassingBlock.init();
        StaffCommands.init();
        dev.arcana.staves.rules.GodMessages.init();
        CastManager.init();
        SetStaffSpellsPayload.init();
        dev.arcana.staves.network.SparkArcPayload.init();
        dev.arcana.staves.registry.ModParticles.init();
        dev.arcana.staves.registry.ModSounds.init();
        dev.arcana.staves.network.CastPayload.init();
        dev.arcana.staves.network.ShakePayload.init();
        NoBlockDrops.init();
        NoHandDigging.init();
        Kick.init();
        Levitation.init();
        MinecraftFeatures.init();
        NoMinecraftItems.init();
        PickUp.init();
        dev.arcana.staves.dev.DevTestStaff.init(); // dev client: a staff with every spell on each join
        LOGGER.info("Arcana: Staves loaded");
    }
}
