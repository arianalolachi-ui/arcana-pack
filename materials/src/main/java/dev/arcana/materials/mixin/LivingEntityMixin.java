package dev.arcana.materials.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.materials.sim.Power;
import dev.arcana.materials.world.Powers;
import dev.arcana.materials.world.Swimming;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What magic liquids change that no event or attribute covers. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float arcana_materials$damage(float amount, ServerLevel level, DamageSource source) {
        return Powers.damage((LivingEntity) (Object) this, source, amount);
    }

    @Inject(method = "aiStep", at = @At("RETURN"))
    private void arcana_materials$swim(CallbackInfo info) {
        Swimming.tick((LivingEntity) (Object) this);
    }

    /** What every enemy asks before it goes for someone. */
    @ModifyReturnValue(method = "canBeSeenAsEnemy", at = @At("RETURN"))
    private boolean arcana_materials$veiled(boolean seen) {
        return seen && !Powers.has((LivingEntity) (Object) this, Power.VEIL);
    }
}
