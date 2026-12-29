package dev.arcana.materials.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.arcana.materials.world.Loose;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/** Any explosion that breaks blocks throws some of them about, whichever mod it comes from. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Shadow
    @Final
    private Vec3 center;

    @WrapMethod(method = "interactWithBlocks")
    private void arcana$throwBlocks(List<BlockPos> blocks, Operation<Void> original) {
        Loose.blast(level, center, blocks, () -> original.call(blocks));
    }
}
