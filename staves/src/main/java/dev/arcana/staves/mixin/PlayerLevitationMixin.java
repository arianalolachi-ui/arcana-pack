package dev.arcana.staves.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.staves.rules.Flight;
import dev.arcana.staves.rules.Levitation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holding jump lifts the player (rules/Levitation). Players are moved by their own client, so this acts there. */
@Mixin(Player.class)
public abstract class PlayerLevitationMixin extends LivingEntity {

    /** Minecraft's air control for a sprinting player: about 5.5 blocks a second. */
    private static final float SPRINTING_IN_AIR = 0.026f;
    private static final double AIR_DRAG = 0.98;

    protected PlayerLevitationMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void arcana$levitate(Vec3 input, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (!player.isLocalPlayer()) {
            return;
        }
        Levitation.step(player, jumping);
        if (Levitation.isRising(player)) {
            Vec3 v = getDeltaMovement();
            // Undo last tick's gravity and drag to get the speed the player really moved at.
            double upward = v.y / AIR_DRAG + getEffectiveGravity();
            setDeltaMovement(v.x, Flight.rise(upward, getAttributeValue(Levitation.SPEED)), v.z);
        }
    }

    /** Noita has one running speed, on the ground and in flight, so flying is as fast as sprinting. */
    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float arcana$airControl(float speed) {
        return Levitation.isRising((Player) (Object) this) ? Math.max(speed, SPRINTING_IN_AIR) : speed;
    }
}
