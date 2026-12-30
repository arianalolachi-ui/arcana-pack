package dev.arcana.bestiary.mixin;

import dev.arcana.bestiary.combat.HerdMember;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Our enemies hit as hard on every difficulty, with a staff too: Minecraft would change that by its own rule. */
@Mixin(DamageSource.class)
public abstract class DamageSourceMixin {

    @Inject(method = "scalesWithDifficulty", at = @At("HEAD"), cancellable = true)
    private void arcana$sameEverywhere(CallbackInfoReturnable<Boolean> cir) {
        if (((DamageSource) (Object) this).getEntity() instanceof HerdMember) {
            cir.setReturnValue(false);
        }
    }
}
