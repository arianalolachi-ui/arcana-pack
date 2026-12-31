package dev.arcana.staves.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.staves.cast.Absence;
import dev.arcana.staves.cast.Thralls;
import dev.arcana.staves.client.StaffSwing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: the held staff plays the cast swing, on top of its normal placement. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {

    @Inject(method = "applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V",
            at = @At("TAIL"))
    private void arcana$staffSwing(PoseStack pose, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && (Absence.isGone(player) || Thralls.isChanged(player))) {
            pose.translate(0.0f, -1000.0f, 0.0f); // out of sight, with the rest of them
            return;
        }
        if (player == null || arm != player.getMainArm()) {
            StaffSwing.letGo();
            return;
        }
        StaffSwing.transformHand(pose, arm, player);
    }

    /** Who is something else, or nowhere, has no bare arm to show either. */
    @Inject(method = "submitPlayerHand", at = @At("HEAD"), cancellable = true)
    private void arcana$noArm(CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && (Absence.isGone(player) || Thralls.isChanged(player))) {
            ci.cancel();
        }
    }
}
