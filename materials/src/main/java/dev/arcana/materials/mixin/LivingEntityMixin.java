package dev.arcana.materials.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.materials.sim.Power;
import dev.arcana.materials.world.Powers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** What magic liquids change that no event or attribute covers. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float arcana_materials$damage(float amount, ServerLevel level, DamageSource source) {
        return Powers.damage((LivingEntity) (Object) this, source, amount);
    }

    /** What every enemy asks before it goes for someone. */
    @ModifyReturnValue(method = "canBeSeenAsEnemy", at = @At("RETURN"))
    private boolean arcana_materials$veiled(boolean seen) {
        return seen && !Powers.has((LivingEntity) (Object) this, Power.VEIL);
    }
}
