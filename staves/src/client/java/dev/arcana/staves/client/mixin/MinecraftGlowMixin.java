package dev.arcana.staves.client.mixin;

import dev.arcana.staves.client.InteractHighlight;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The staff on the ground you aim at glows, for you only (client/InteractHighlight). */
@Mixin(Minecraft.class)
public abstract class MinecraftGlowMixin {

    @Inject(method = "shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"),
            cancellable = true)
    private void arcana$aimedStaffGlows(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (InteractHighlight.glows(entity)) {
            cir.setReturnValue(true);
        }
    }
}
