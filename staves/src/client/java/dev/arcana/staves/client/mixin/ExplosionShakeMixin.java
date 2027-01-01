package dev.arcana.staves.client.mixin;

import dev.arcana.staves.client.ScreenShake;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every explosion shakes the picture of whoever is near, whichever mod made it. At the end: by then it is the client's own thread. */
@Mixin(ClientPacketListener.class)
public abstract class ExplosionShakeMixin {

    @Inject(method = "handleExplosion", at = @At("TAIL"))
    private void arcana$shake(ClientboundExplodePacket packet, CallbackInfo ci) {
        ScreenShake.blast(packet.center(), packet.radius());
    }
}
