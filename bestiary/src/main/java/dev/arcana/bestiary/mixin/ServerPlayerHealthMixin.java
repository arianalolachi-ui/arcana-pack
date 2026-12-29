package dev.arcana.bestiary.mixin;

import dev.arcana.bestiary.health.PlayerHealth;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Peaceful difficulty heals players by itself; under the pack's health rules nothing does. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHealthMixin {

    @Inject(method = "tickRegeneration", at = @At("HEAD"), cancellable = true)
    private void arcana$noPeacefulHealing(CallbackInfo ci) {
        if (PlayerHealth.has((ServerPlayer) (Object) this)) {
            ci.cancel();
        }
    }
}
