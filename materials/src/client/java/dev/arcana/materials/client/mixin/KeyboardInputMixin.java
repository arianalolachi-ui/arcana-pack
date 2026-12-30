package dev.arcana.materials.client.mixin;

import dev.arcana.materials.sim.Power;
import dev.arcana.materials.world.Powers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever is muddled walks the other way than they mean to. */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends ClientInput {

    @Inject(method = "tick", at = @At("TAIL"))
    private void arcana_materials$muddle(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Powers.has(mc.player, Power.MUDDLE)) {
            return;
        }
        Input k = keyPresses;
        keyPresses = new Input(k.backward(), k.forward(), k.right(), k.left(), k.jump(), k.shift(), k.sprint());
        moveVector = moveVector.negated();
    }
}
