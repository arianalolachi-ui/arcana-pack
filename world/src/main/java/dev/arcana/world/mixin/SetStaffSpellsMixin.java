package dev.arcana.world.mixin;

import dev.arcana.staves.network.SetStaffSpellsPayload;
import dev.arcana.world.rest.StaffEditing;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server turns down changes to a staff outside rest rooms, whatever the client sends. */
@Mixin(value = SetStaffSpellsPayload.class, remap = false)
abstract class SetStaffSpellsMixin {
    @Inject(method = "apply", at = @At("HEAD"), cancellable = true)
    private static void arcanaWorld$onlyInRestRooms(ServerPlayer player, SetStaffSpellsPayload payload, CallbackInfo ci) {
        if (!StaffEditing.allowed(player)) {
            ci.cancel();
        }
    }
}
