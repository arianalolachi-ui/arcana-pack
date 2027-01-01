package dev.arcana.staves.client.mixin;

import dev.arcana.staves.client.ScreenShake;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture shakes (client/ScreenShake): right after the camera has taken the player's view, before anything is worked out from it. */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Shadow
    @Final
    private Quaternionf rotation;

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V",
            shift = At.Shift.AFTER))
    private void arcana$shake(DeltaTracker time, CallbackInfo ci) {
        ScreenShake.turn(rotation);
    }
}
