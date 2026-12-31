package dev.arcana.gamecheck;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Says in the log whenever Minecraft moves the camera by itself: the tilt of being hurt, and the sway of walking. */
final class CameraWatch {

    private static boolean on;
    private static float health;
    private static Vec3 place = Vec3.ZERO;
    private static float most;
    private static float yaw;

    private CameraWatch() {
    }

    static void start() {
        if (!on) {
            on = true;
            ClientTickEvents.END_CLIENT_TICK.register(CameraWatch::tick);
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        float now = mc.player.getHealth();
        if (mc.player.hurtTime > 0 && mc.player.hurtTime >= mc.player.hurtDuration - 1) {
            ServerPlayer there = mc.getSingleplayerServer() == null ? null
                    : mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            say("tilt, hurtTime " + mc.player.hurtTime + ", side " + mc.player.getHurtDir() + ", health " + health + " to "
                    + now + " of " + mc.player.getMaxHealth() + ", last damage "
                    + (there == null || there.getLastDamageSource() == null ? "none" : there.getLastDamageSource().type().msgId()));
        }
        float bob = mc.player.avatarState().getInterpolatedBob(1);
        if (bob > 0.01F) {
            most = Math.max(most, bob);
        } else if (most > 0) {
            say("sway until now, at most " + most);
            most = 0;
        }
        if (mc.player.position().distanceTo(place) > 8) {
            say("moved from " + place + " to " + mc.player.position() + (mc.player.isSpectator() ? ", spectator" : ""));
        }
        float turned = net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - yaw);
        if (Math.abs(turned) > 3) {
            say("turned " + (turned > 0 ? "right" : "left") + " by " + Math.abs(turned));
        }
        yaw = mc.player.getYRot();
        place = mc.player.position();
        health = now;
    }

    private static void say(String what) {
        System.out.println("[gamecheck] camera, tick " + Minecraft.getInstance().player.tickCount + ": " + what);
    }
}
