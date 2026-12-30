package dev.arcana.perks.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.FoePerks;
import dev.arcana.perks.state.Legs;
import dev.arcana.perks.state.PerkEffects;
import dev.arcana.perks.state.PerkManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** What perks change about a player that no event or attribute covers. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float arcana_perks$damageTaken(float amount, ServerLevel level, DamageSource source) {
        return PerkEffects.damageTaken((LivingEntity) (Object) this, source, amount);
    }

    /** Not an attribute: whatever raises the maximum later must not get past Brittle Fury's limit. */
    @ModifyReturnValue(method = "getMaxHealth", at = @At("RETURN"))
    private float arcana_perks$maxHealth(float max) {
        return PerkEffects.maxHealth((LivingEntity) (Object) this, max);
    }

    /** Unseen: what every enemy asks before it goes for someone. */
    @ModifyReturnValue(method = "canBeSeenAsEnemy", at = @At("RETURN"))
    private boolean arcana_perks$seen(boolean seen) {
        return seen && !((Object) this instanceof Player player && FoePerks.isUnseen(player));
    }

    /** Many Legs and Long Legs: any wall is a ladder... */
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean arcana_perks$climbs(boolean climbs) {
        return climbs || (Object) this instanceof Player player && Legs.clings(player);
    }

    /** ...that you don't slide down. Crouching lets go. */
    @ModifyReturnValue(method = "isSuppressingSlidingDownLadder", at = @At("RETURN"))
    private boolean arcana_perks$holdsOn(boolean holds) {
        return holds || (Object) this instanceof Player player && Legs.clings(player);
    }

    @ModifyReturnValue(method = "canBreatheUnderwater", at = @At("RETURN"))
    private boolean arcana_perks$breathes(boolean breathes) {
        return breathes || (Object) this instanceof Player player && PerkManager.has(player, Perks.DEEP_BREATH);
    }
}
