package dev.arcana.staves.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.staves.rules.MinecraftFeatures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No experience, so no bar and no level above the hotbar (rules/MinecraftFeatures). */
@Mixin(MultiPlayerGameMode.class)
public abstract class NoExperienceBarMixin {

    @ModifyReturnValue(method = "hasExperience", at = @At("RETURN"))
    private boolean arcana$noExperience(boolean has) {
        Minecraft mc = Minecraft.getInstance();
        return has && (mc.player == null || MinecraftFeatures.areOn(mc.player));
    }
}
