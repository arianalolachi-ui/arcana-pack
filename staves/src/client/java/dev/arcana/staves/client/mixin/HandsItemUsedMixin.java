package dev.arcana.staves.client.mixin;

import dev.arcana.staves.item.StaffItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla drops the held item out of view and raises it again after every right-click that "succeeds". A staff
 * accepts every right-click (so holding keeps firing), so spamming it while it waits made the staff bob off screen.
 * Staves skip that re-raise: a cast shows as the swing (StaffSwing), a refused pull as a red message and a click.
 */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class HandsItemUsedMixin {

    @Inject(method = "itemUsed(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"), cancellable = true)
    private void arcana$noStaffReRaise(InteractionHand hand, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getItemInHand(hand).getItem() instanceof StaffItem) {
            ci.cancel();
        }
    }
}
