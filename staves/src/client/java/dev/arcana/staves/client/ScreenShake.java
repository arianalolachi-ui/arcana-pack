package dev.arcana.staves.client;

import dev.arcana.staves.network.ShakePayload;
import dev.arcana.staves.rules.Shake;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Shakes the picture for explosions (mixin/ExplosionShakeMixin) and for what the server says ({@link ShakePayload}). Only the
 * picture: where you aim stays where it is. Minecraft's accessibility option "Distortion Effects" turns it down, or off at 0.
 */
public final class ScreenShake {

    private static double strength;
    private static long since;

    private ScreenShake() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ShakePayload.TYPE, (payload, context) -> add(payload.strength()));
    }

    /** The stronger of two shakes counts; they don't add up. */
    private static void add(double more) {
        double left = left();
        if (more > left) {
            strength = more;
            since = Util.getMillis();
        }
    }

    public static void blast(Vec3 at, double radius) {
        add(Shake.ofBlast(radius, Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(at)));
    }

    private static double left() {
        return Shake.left(strength, (Util.getMillis() - since) / 1000.0);
    }

    /** Turns the camera about its own sideways and upright axes. About the third one it would lean. */
    public static void turn(Quaternionf camera) {
        double degrees = Shake.degrees(left()) * Minecraft.getInstance().options.screenEffectScale().get();
        if (degrees > 0.0) {
            double[] place = Shake.place(Util.getMillis() / 1000.0);
            camera.rotateX((float) Math.toRadians(degrees * place[1])).rotateY((float) Math.toRadians(degrees * place[0]));
        }
    }
}
