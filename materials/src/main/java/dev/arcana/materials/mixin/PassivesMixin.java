package dev.arcana.materials.mixin;

import dev.arcana.materials.world.Shocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The torch that sparks: a bad idea in water, in Noita too. */
@Pseudo
@Mixin(targets = "dev.arcana.staves.cast.Passives", remap = false)
abstract class PassivesMixin {
    private static final double TORCH_REACH = 0.5;

    @Inject(method = "shock", at = @At("HEAD"))
    private static void arcana_materials$charge(ServerLevel level, ServerPlayer player, Vec3 at, CallbackInfo info) {
        Shocks.near(level, at, TORCH_REACH, Shocks.WEAK, player);
    }
}
