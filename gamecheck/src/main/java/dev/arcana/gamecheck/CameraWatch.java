package dev.arcana.gamecheck;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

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
        shaken(mc);
        place = mc.player.position();
        health = now;
    }

    /** How far the picture is from where the player looks. Only right while they stand still. */
    private static void shaken(Minecraft mc) {
        Quaternionf off = new Quaternionf().rotationYXZ((float) Math.PI - mc.player.getYRot() * Mth.DEG_TO_RAD,
                -mc.player.getXRot() * Mth.DEG_TO_RAD, 0.0F).conjugate().mul(mc.gameRenderer.mainCamera().rotation());
        Vector3f turn = off.getEulerAnglesYXZ(new Vector3f()).mul(Mth.RAD_TO_DEG);
        if (Math.abs(turned(mc)) < 0.01F && turn.length() > 0.02F && turn.length() < 10.0F) {
            say(String.format(Locale.ROOT, "picture off by %.2f up, %.2f sideways, leaning %.3f degrees", turn.x, turn.y, turn.z));
        }
        before = mc.player.getYRot() + mc.player.getXRot();
    }

    private static float before;

    private static float turned(Minecraft mc) {
        return mc.player.getYRot() + mc.player.getXRot() - before;
    }

    private static void say(String what) {
        System.out.println("[gamecheck] camera, tick " + Minecraft.getInstance().player.tickCount + ": " + what);
    }
}
