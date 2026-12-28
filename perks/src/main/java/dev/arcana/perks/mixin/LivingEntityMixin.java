package dev.arcana.perks.mixin;

import dev.arcana.perks.state.PerkEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Fabric's damage events can only block damage; perks also need to change how much it is. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float arcana_perks$damageTaken(float amount, ServerLevel level, DamageSource source) {
        return PerkEffects.damageTaken((LivingEntity) (Object) this, source, amount);
    }
}
