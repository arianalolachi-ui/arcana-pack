package dev.arcana.staves.mixin;

import dev.arcana.staves.rules.MinecraftFeatures;
import dev.arcana.staves.rules.NoMinecraftItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Workbenches, furnaces, beds and the like don't react to a right click (rules/MinecraftFeatures). */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class MinecraftBlocksMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void arcana$noUse(ItemStack stack, Level level, Player player, InteractionHand hand, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        arcana$passIfOut(player, cir);
        if (!cir.isCancelled() && NoMinecraftItems.areUseless(stack, player)) {
            cir.setReturnValue(InteractionResult.TRY_WITH_EMPTY_HAND); // a bucket at a cauldron; a chest still opens
        }
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void arcana$noUse(Level level, Player player, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        arcana$passIfOut(player, cir);
    }

    private void arcana$passIfOut(Player player, CallbackInfoReturnable<InteractionResult> cir) {
        if (MinecraftFeatures.isOut((BlockBehaviour.BlockStateBase) (Object) this, player)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
