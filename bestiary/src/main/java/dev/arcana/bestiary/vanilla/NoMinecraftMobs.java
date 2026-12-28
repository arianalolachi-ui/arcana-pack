package dev.arcana.bestiary.vanilla;

import dev.arcana.bestiary.ArcanaBestiary;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * Takes every Minecraft mob out of the world: monsters, animals, villagers and bosses (docs/DESIGN.md section 11).
 * A mob counts as Minecraft's when its entity type is registered under {@code minecraft:}, so our own enemies pass.
 */
public class NoMinecraftMobs implements ModInitializer {
    /** Marks a mob that came from a command, so it is still let in when its chunk is loaded again. */
    public static final String SUMMONED_TAG = ArcanaBestiary.MOD_ID + ".summoned";

    @Override
    public void onInitialize() {
        // Every entity passes here, new or loaded from disk: natural and chunk-generation spawns, spawners, structures,
        // spawn eggs, breeding, summoned bosses, and mobs saved in a world from before this mod.
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) -> allow(entity, reason));

        // The gate alone would do, but without this the game would keep picking and building mobs for it to turn away.
        BiomeModifications.create(ArcanaBestiary.id("no_minecraft_mobs")).add(ModificationPhase.REMOVALS,
                BiomeSelectors.all(),
                biome -> biome.getMobSpawnSettings().removeSpawns((category, spawn) -> isMinecrafts(spawn.type())));
    }

    private static boolean allow(Entity entity, EntitySpawnReason reason) {
        if (!(entity instanceof Mob) || !isMinecrafts(entity.getType())) {
            return true;
        }
        // The dev menu's practice target is a summoned husk; /summon needs command rights, so players don't meet these.
        if (reason == EntitySpawnReason.COMMAND) {
            entity.addTag(SUMMONED_TAG);
            return true;
        }
        return entity.entityTags().contains(SUMMONED_TAG);
    }

    public static boolean isMinecrafts(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }
}
