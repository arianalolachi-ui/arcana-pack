package dev.arcana.bestiary.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.arcana.bestiary.engine.PlayerRules;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.bestiary.health.PlayerHealth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** What hits and healing do under the pack's health rules (docs/DESIGN.md section 3b). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealthMixin {
    @Shadow public int damageCooldownTime;
    @Shadow protected float lastHurt;

    /**
     * Players take what {@link HitRules} says. And a hit of the pack's own always counts: the game's half second of
     * protection after a hit neither stops it nor starts from it, so every bolt of a burst lands. Minecraft's own
     * damage keeps that protection, because fire, lava and cactus deal theirs every tick and count on it.
     */
    @WrapMethod(method = "hurtServer")
    private boolean arcana$hit(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        boolean player = (Object) this instanceof Player;
        if (player && !PlayerHealth.isOn(level)) {
            return original.call(level, source, amount);
        }
        if (player && amount > 0.0f) {
            amount = HitRules.playerTakes(source, amount);
            if (amount <= 0.0f) {
                return false;
            }
        }
        if (!HitRules.onOurScale(source)) {
            return original.call(level, source, amount);
        }
        int cooldown = damageCooldownTime;
        float last = lastHurt;
        damageCooldownTime = 0;
        boolean hurt = original.call(level, source, amount);
        damageCooldownTime = cooldown;
        lastHurt = last;
        return hurt;
    }

    /** Potions and everything else of Minecraft's that heals does it in half-hearts. */
    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float arcana$heal(float amount) {
        return PlayerHealth.has((LivingEntity) (Object) this) ? (float) PlayerRules.fromVanilla(amount) : amount;
    }
}
