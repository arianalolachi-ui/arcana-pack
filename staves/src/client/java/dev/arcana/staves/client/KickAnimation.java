package dev.arcana.staves.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.arcana.staves.network.KickAnimPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.HashMap;
import java.util.Map;

/**
 * The leg of a kick (rules/Kick). In third person the player model's right leg swings up; in first person, where
 * Minecraft draws no body, the same leg (with your skin's trousers) comes up from below. Only the drawing happens
 * here: what the kick hits is the server's business. Angles and positions are first guesses to tune in game.
 */
public final class KickAnimation {

    /** Length of a kick, in ticks: out fast, held for a moment, back slower. */
    private static final float DURATION = 8.0f;
    private static final float OUT = 0.25f;
    private static final float HOLD = 0.45f;

    /** Third person: how far the leg rises, in radians. */
    private static final float LEG_RISE = 1.45f;

    /** First person: hip position (right, up, toward you), at rest out of sight and at full stretch; leg angle. */
    private static final float HIP_X = 0.14f;
    private static final float HIP_Y_REST = -1.5f, HIP_Y_OUT = -0.55f;
    private static final float HIP_Z = -0.2f;
    private static final float ANGLE_REST = 20.0f, ANGLE_OUT = 88.0f;

    /** Entity id to the game time its kick started. */
    private static final Map<Integer, Long> KICKS = new HashMap<>();

    private KickAnimation() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(KickAnimPayload.TYPE,
                (payload, context) -> start(payload.entityId()));
    }

    public static void start(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        KICKS.values().removeIf(started -> now - started > DURATION || now < started);
        KICKS.put(entityId, now);
    }

    /** How far out this player's leg is right now, from 0 (not kicking) to 1 (fully out). */
    private static float stretch(int entityId) {
        Long started = KICKS.get(entityId);
        Minecraft mc = Minecraft.getInstance();
        if (started == null || mc.level == null) {
            return 0.0f;
        }
        float age = mc.level.getGameTime() - started
                + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float t = age / DURATION;
        if (t < 0.0f || t >= 1.0f) {
            return 0.0f;
        }
        float s = t < OUT ? t / OUT : t < HOLD ? 1.0f : 1.0f - (t - HOLD) / (1.0f - HOLD);
        return s * s * (3.0f - 2.0f * s);
    }

    /** Third person: raises the right leg on top of whatever the walk cycle is doing. */
    public static void poseLeg(ModelPart rightLeg, int entityId) {
        float s = stretch(entityId);
        if (s > 0.0f) {
            rightLeg.xRot += (-LEG_RISE - rightLeg.xRot) * s;
            rightLeg.zRot += -rightLeg.zRot * s;
        }
    }

    /** First person: draws the leg in camera space (x right, y up, z toward you). */
    public static void submitFirstPerson(PoseStack pose, SubmitNodeCollector collector, AvatarRenderState player) {
        float s = stretch(player.id);
        if (s <= 0.0f || player.isInvisible) {
            return;
        }
        PlayerModel model = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).getModel();
        ModelPart leg = model.rightLeg;
        leg.resetPose();
        leg.visible = true;
        model.rightPants.visible = player.showRightPants;
        PartPose rest = leg.getInitialPose();

        pose.pushPose();
        pose.translate(HIP_X, HIP_Y_REST + (HIP_Y_OUT - HIP_Y_REST) * s, HIP_Z);
        pose.rotateDegrees(Axis.XP, ANGLE_REST + (ANGLE_OUT - ANGLE_REST) * s);
        pose.scale(-1.0f, -1.0f, 1.0f); // model space: y points down the leg
        pose.translate(-rest.x() / 16.0f, -rest.y() / 16.0f, -rest.z() / 16.0f); // hip at the origin
        collector.submitModelPart(leg, pose, RenderTypes.entityTranslucent(player.skin.body().texturePath()),
                player.lightCoords, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }
}
