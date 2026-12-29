package dev.arcana.materials.mixin;

import dev.arcana.materials.world.Simulations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the simulation about every block the game changes (players, explosions, spells, commands), so it can wake what
 * is next to it. The simulation's own writes go straight into the chunk section and don't come through here.
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void arcana$blockChanged(BlockPos pos, BlockState state, int flags,
                                     CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() != null && ((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level) {
            Simulations.blockChanged(level, pos);
        }
    }
}
