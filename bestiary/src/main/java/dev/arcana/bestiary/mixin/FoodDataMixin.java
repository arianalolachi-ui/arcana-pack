package dev.arcana.bestiary.mixin;

import dev.arcana.bestiary.health.PlayerHealth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hunger, starving and healing on a full stomach are all in this one method, and Noita has none of them. */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @Shadow private int foodLevel;
    @Shadow private float exhaustionLevel;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void arcana$noHunger(ServerPlayer player, CallbackInfo ci) {
        if (PlayerHealth.has(player)) {
            foodLevel = 20; // full: a hungry player can't sprint
            exhaustionLevel = 0.0f;
            ci.cancel();
        }
    }
}
