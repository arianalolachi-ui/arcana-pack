package dev.arcana.staves.client.mixin;

import dev.arcana.staves.cast.Absence;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Someone who is nowhere isn't drawn at all; Minecraft's invisible creatures still show what they hold. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityNowhereMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void arcana$nowhere(Entity entity, Frustum culler, double x, double y, double z, float partialTicks,
                                CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof LivingEntity who && Absence.isGone(who)) {
            cir.setReturnValue(false);
        }
    }
}
