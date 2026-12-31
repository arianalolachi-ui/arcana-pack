package dev.arcana.materials.mixin;

import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.materials.world.Shocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The lightning of enemies does what a staff's does. */
@Pseudo
@Mixin(targets = "dev.arcana.bestiary.combat.FlyingShot", remap = false)
abstract class FlyingShotMixin {
    /** From its middle, so one that bursts on a wall or a floor still finds the metal in it. */
    private static final double REACH = 0.8;

    @Shadow
    @Final
    ServerLevel level;
    @Shadow
    @Final
    EnemyShot kind;
    @Shadow
    @Final
    private Entity shooter;
    @Shadow
    private Vec3 pos;

    @Inject(method = "tick", at = @At("RETURN"))
    private void arcana_materials$charge(CallbackInfoReturnable<Boolean> info) {
        if (kind.electric()) {
            Shocks.near(level, pos, REACH, Shocks.STRONG, shooter);
        }
    }
}
