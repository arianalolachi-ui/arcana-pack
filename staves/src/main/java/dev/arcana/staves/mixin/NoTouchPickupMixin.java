package dev.arcana.staves.mixin;

import dev.arcana.staves.rules.PickUp;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Walking over an item leaves it where it is (rules/PickUp). */
@Mixin(ItemEntity.class)
public abstract class NoTouchPickupMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void arcana$onlyWithTheKey(Player player, CallbackInfo ci) {
        if (PickUp.needsKey(player, ((ItemEntity) (Object) this).getItem())) {
            ci.cancel();
        }
    }
}
