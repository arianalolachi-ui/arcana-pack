package dev.arcana.staves.mixin;

import dev.arcana.staves.rules.MinecraftFeatures;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lily pads are placed without {@link MinecraftItemUseMixin} being asked, so placing itself is stopped too. */
@Mixin(BlockItem.class)
public abstract class MinecraftBlockPlaceMixin {

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void arcana$noPlacing(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (MinecraftFeatures.cannotBuildWith((BlockItem) (Object) this, context.getPlayer())) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
