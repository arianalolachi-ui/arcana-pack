package dev.arcana.materials.mixin;

import dev.arcana.materials.world.Cold;
import dev.arcana.materials.world.Shocks;
import dev.arcana.staves.engine.Area;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A field of lightning charges the water and metal in it, and one of frost freezes what it can. */
@Pseudo
@Mixin(targets = "dev.arcana.staves.cast.Areas", remap = false)
abstract class AreasMixin {

    @Inject(method = "act", at = @At("HEAD"))
    private static void arcana_materials$charge(ServerLevel level, @Coerce Object self, Entity caster, Vec3 at, Area area,
            double strength, CallbackInfo info) {
        if (area.kind() == Area.Kind.SHOCK && strength > 0) {
            Shocks.near(level, at, area.radius(), Shocks.STRONG, caster);
        }
        if (area.kind() == Area.Kind.FREEZE) {
            Cold.around(level, at, area.radius());
        }
    }
}
