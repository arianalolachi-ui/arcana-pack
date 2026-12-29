package dev.arcana.world.gametest.mixin;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Minecraft's test server leaves out the dimensions of mods and data packs; a real world has them. */
@Mixin(GameTestServer.class)
abstract class GameTestServerMixin {

    @Redirect(method = "lambda$create$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/WorldDimensions;bake(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/level/levelgen/WorldDimensions$Complete;"))
    private static WorldDimensions.Complete arcana$withOurDimensions(WorldDimensions preset, Registry<LevelStem> none,
                                                                     LevelSettings settings,
                                                                     WorldLoader.DataLoadContext context) {
        return preset.bake(context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM));
    }
}
