package dev.arcana.staves.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.staves.client.StaffSwing;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person: tells the swing which arm carries the staff, so its stroke can follow the crystal (StaffSwing). */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState, M extends EntityModel<S>>
        extends RenderLayer<S, M> {

    private ItemInHandLayerMixin(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void arcana$hold(S state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose,
                             SubmitNodeCollector collector, int light, CallbackInfo ci) {
        StaffSwing.holdInArm(pose, state, stack, arm, getParentModel());
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void arcana$letGo(S state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose,
                              SubmitNodeCollector collector, int light, CallbackInfo ci) {
        StaffSwing.letGo();
    }
}
