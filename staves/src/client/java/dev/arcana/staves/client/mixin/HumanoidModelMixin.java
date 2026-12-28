package dev.arcana.staves.client.mixin;

import dev.arcana.staves.client.KickAnimation;
import dev.arcana.staves.client.StaffSwing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person (other players, and yourself in F5): the staff-holding arm plays the cast swing, and a kick raises the leg. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void arcana$staffSwing(HumanoidRenderState state, CallbackInfo ci) {
        StaffSwing.Swing swing = StaffSwing.current(state.getMainHandItemStack());
        if (swing != null) {
            HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
            StaffSwing.poseArm(self.getArm(state.mainArm), state.mainArm, swing);
        }
        if (state instanceof AvatarRenderState player) {
            KickAnimation.poseLeg(((HumanoidModel<?>) (Object) this).rightLeg, player.id);
        }
    }
}
