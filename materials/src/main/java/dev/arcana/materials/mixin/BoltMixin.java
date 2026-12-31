package dev.arcana.materials.mixin;

import dev.arcana.materials.world.Cold;
import dev.arcana.materials.world.Shocks;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Mods;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A staff's lightning, and any bolt with a charge, sends electricity through the water and metal it meets; bolts of frost
 * freeze the liquid they reach.
 */
@Pseudo
@Mixin(targets = "dev.arcana.staves.cast.Bolt", remap = false)
abstract class BoltMixin {
    /** Blocks around a bolt of frost, and around where it bursts, that freeze. */
    private static final double COLD = 0.6;
    private static final double BLAST = 2.5;

    @Shadow
    @Final
    private ServerLevel level;
    @Shadow
    @Final
    private UUID casterId;
    @Shadow
    @Final
    private Mods mods;
    @Shadow
    @Final
    private BoltParams params;

    @Shadow
    private boolean isElectric() {
        throw new AssertionError();
    }

    /** Called once for the stretch it flew this tick, up to what it ran into. */
    @Inject(method = "trail", at = @At("HEAD"))
    private void arcana_materials$charge(Vec3 from, Vec3 to, CallbackInfo info) {
        if (isElectric() || mods.charge() > 0) {
            Shocks.along(level, from, to, isElectric() ? Shocks.STRONG : Shocks.WEAK, level.getEntity(casterId));
        }
        if (params.effect() == BoltParams.Effect.FREEZE) {
            Cold.around(level, to, COLD);
        }
    }

    @Inject(method = "explode", at = @At("HEAD"))
    private void arcana_materials$freeze(Entity caster, Vec3 at, List<?> spawned, CallbackInfo info) {
        if (params.effect() == BoltParams.Effect.FREEZE) {
            Cold.around(level, at, BLAST);
        }
    }
}
