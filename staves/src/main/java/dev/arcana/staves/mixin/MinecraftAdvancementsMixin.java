package dev.arcana.staves.mixin;

import dev.arcana.staves.rules.MinecraftFeatures;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nobody earns Minecraft's advancements, or the recipes they unlock (rules/MinecraftFeatures). Earned ones stay. */
@Mixin(PlayerAdvancements.class)
public abstract class MinecraftAdvancementsMixin {

    @Shadow
    private ServerPlayer player;

    @Inject(method = "award", at = @At("HEAD"), cancellable = true)
    private void arcana$noMinecraftAdvancements(AdvancementHolder advancement, String criterion,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (MinecraftFeatures.isOut(advancement.id(), player.level())) {
            cir.setReturnValue(false);
        }
    }
}
