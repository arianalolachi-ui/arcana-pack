package dev.arcana.materials.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.arcana.materials.world.Loose;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Blocks that somebody breaks by spell leave a bit of loose matter now and then. */
@Mixin(Level.class)
abstract class LevelMixin {
    @WrapMethod(method = "destroyBlock")
    private boolean arcana$digLoose(BlockPos pos, boolean drops, Entity breaker, int limit, Operation<Boolean> original) {
        if (breaker != null && (Object) this instanceof ServerLevel level) {
            return Loose.dig(level, pos, () -> original.call(pos, drops, breaker, limit));
        }
        return original.call(pos, drops, breaker, limit);
    }
}
