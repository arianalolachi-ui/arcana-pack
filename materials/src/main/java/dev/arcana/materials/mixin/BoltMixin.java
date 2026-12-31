package dev.arcana.materials.mixin;

import dev.arcana.materials.world.Shocks;
import dev.arcana.staves.engine.Mods;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A staff's lightning, and any bolt with a charge, sends electricity through the water and metal it meets. */
@Pseudo
@Mixin(targets = "dev.arcana.staves.cast.Bolt", remap = false)
abstract class BoltMixin {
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
    private boolean isElectric() {
        throw new AssertionError();
    }

    /** Called once for the stretch it flew this tick, up to what it ran into. */
    @Inject(method = "trail", at = @At("HEAD"))
    private void arcana_materials$charge(Vec3 from, Vec3 to, CallbackInfo info) {
        if (isElectric() || mods.charge() > 0) {
            Shocks.along(level, from, to, isElectric() ? Shocks.STRONG : Shocks.WEAK, level.getEntity(casterId));
        }
    }
}
