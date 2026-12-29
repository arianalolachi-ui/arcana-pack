package dev.arcana.staves.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.staves.client.KickAnimation;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: your leg comes into view while you kick (client/KickAnimation). */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonKickMixin {

    @Inject(method = "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/client/renderer/state/level/PlayerRenderState;"
            + "Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V", at = @At("HEAD"))
    private void arcana$kickLeg(float partial, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState player,
                                FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
        if (player.avatarRenderState != null) {
            KickAnimation.submitFirstPerson(pose, collector, player.avatarRenderState);
        }
    }
}
