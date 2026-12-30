package dev.arcana.staves.mixin;

import dev.arcana.staves.rules.MinecraftFeatures;
import dev.arcana.staves.rules.NoMinecraftItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft's items do nothing to a block: no placing, tilling, lighting, fertilising (rules/MinecraftFeatures). */
@Mixin(ItemStack.class)
public abstract class MinecraftItemUseMixin {

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void arcana$notOnBlocks(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (MinecraftFeatures.cannotBuildWith(((ItemStack) (Object) this).getItem(), context.getPlayer())) {
            cir.setReturnValue(InteractionResult.PASS); // food held at a block is still eaten
        }
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void arcana$notAtAll(Level level, Player player, InteractionHand hand,
                                 CallbackInfoReturnable<InteractionResult> cir) {
        if (NoMinecraftItems.areUseless((ItemStack) (Object) this, player)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
