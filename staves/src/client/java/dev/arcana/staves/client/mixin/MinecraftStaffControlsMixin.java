package dev.arcana.staves.client.mixin;

import dev.arcana.staves.client.KickControls;
import dev.arcana.staves.client.PickUpControls;
import dev.arcana.staves.client.StaffControls;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While a staff is held, its mouse buttons do staff things (client/StaffControls): left click doesn't attack or break
 * blocks, and right click doesn't use the item when it is the aim button. With an empty hand, left click is a kick
 * (client/KickControls) and never digs. Right click at an item on the ground picks it up, whatever is held
 * (client/PickUpControls).
 */
@Mixin(Minecraft.class)
public abstract class MinecraftStaffControlsMixin {

    @Inject(method = "startAttack()Z", at = @At("HEAD"), cancellable = true)
    private void arcana$staffStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (StaffControls.blocksAttack((Minecraft) (Object) this)) {
            cir.setReturnValue(false);
        } else if (KickControls.replacesPunch((Minecraft) (Object) this)) {
            KickControls.kick((Minecraft) (Object) this);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack(Z)V", at = @At("HEAD"), cancellable = true)
    private void arcana$staffContinueAttack(boolean down, CallbackInfo ci) {
        if (StaffControls.blocksAttack((Minecraft) (Object) this)
                || KickControls.replacesDigging((Minecraft) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
    private void arcana$staffStartUse(CallbackInfo ci) {
        if (PickUpControls.use((Minecraft) (Object) this) || StaffControls.blocksUse((Minecraft) (Object) this)) {
            ci.cancel();
        }
    }
}
