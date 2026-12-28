package dev.arcana.staves.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Destroyed blocks drop nothing (rules/NoBlockDrops), and that includes experience from ores and spawners. */
@Mixin(Block.class)
public abstract class BlockExperienceMixin {

    @Inject(method = "popExperience(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)V",
            at = @At("HEAD"), cancellable = true)
    private void arcana$noBlockExperience(ServerLevel level, BlockPos pos, int amount, CallbackInfo ci) {
        ci.cancel();
    }
}
