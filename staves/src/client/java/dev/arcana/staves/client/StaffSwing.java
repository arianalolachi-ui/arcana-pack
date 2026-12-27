package dev.arcana.staves.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.registry.ModSounds;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import com.mojang.math.Axis;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * The swing a staff makes on each cast. Three swings play in a loop, one per cast:
 * <ol start="0">
 *   <li>a diagonal cut from top right to bottom left,</li>
 *   <li>a level sweep from left to right,</li>
 *   <li>a diagonal cut from bottom left to top right,</li>
 * </ol>
 * then back to the first. Which swing and how far along it is come from the staff's own data (cast count and the
 * game time of the last cast, see {@code StaffData}), which every client receives with the item, so the caster
 * and everyone watching see the same swing without any extra packets.
 *
 * <p>Each swing draws a smooth white stroke along its arc (thick in the middle, tapering at both ends) and plays a
 * quiet swish.
 *
 * <p>Directions are for a right-handed player; a left-handed player gets the mirror image. Angles are guesses
 * to tune in game.
 */
public final class StaffSwing {

    /** Length of one swing, in ticks. */
    private static final float DURATION = 14.0f;
    /** The swing eases in over the first part, sweeps, then eases back to the normal pose. */
    private static final float IN = 0.12f;
    private static final float OUT = 0.72f;

    /** A swing in progress: which of the three, how far along (0..1). */
    public record Swing(int pattern, float t) {
        /** 0..1 through the sweep itself, smoothed. */
        float sweep() {
            float s = Math.clamp((t - IN) / (OUT - IN), 0.0f, 1.0f);
            return s * s * (3.0f - 2.0f * s);
        }

        /** How strongly the swing pose replaces the normal pose (fades in and out). */
        float weight() {
            if (t < IN) {
                return t / IN;
            }
            return t > OUT ? 1.0f - (t - OUT) / (1.0f - OUT) : 1.0f;
        }
    }

    private StaffSwing() {
    }

    /** The swing this staff stack is making right now, or null. */
    public static Swing current(ItemStack stack) {
        return current(stack, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }

    private static Swing current(ItemStack stack, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(stack.getItem() instanceof StaffItem)) {
            return null;
        }
        StaffData data = stack.get(ModComponents.STAFF_DATA);
        if (data == null || data.swings() <= 0) {
            return null;
        }
        float t = (mc.level.getGameTime() - data.swingTick() + partial) / DURATION;
        if (t < 0.0f || t >= 1.0f) {
            return null;
        }
        return new Swing(Math.floorMod(data.swings() - 1, 3), t);
    }

    private static float lerp(float a, float b, float s) {
        return a + (b - a) * s;
    }

    // ---- third person: arm angles (radians) for a right arm, start and end of each swing ----

    // {xRot, yRot, zRot} at the start and at the end. xRot -pi is straight up, -pi/2 straight ahead;
    // yRot > 0 turns the right arm outward (to the player's right), < 0 across the body.
    private static final float[][][] ARM = {
            {{-3.5f, 1.4f, 0.6f}, {0.35f, -1.6f, -0.45f}},  // top right (behind the head) -> bottom left (past the hip)
            {{-1.55f, -2.1f, 0.0f}, {-1.55f, 1.9f, 0.0f}},  // far left -> far right
            {{0.35f, -1.6f, -0.45f}, {-3.5f, 1.4f, 0.6f}},  // bottom left -> top right
    };

    /** Overrides the arm's pose (already set up by the model) with the swing, blended in and out. */
    public static void poseArm(ModelPart arm, HumanoidArm side, Swing swing) {
        float[][] p = ARM[swing.pattern()];
        float s = swing.sweep();
        float w = swing.weight();
        float mirror = side == HumanoidArm.RIGHT ? 1.0f : -1.0f;
        arm.xRot = lerp(arm.xRot, lerp(p[0][0], p[1][0], s), w);
        arm.yRot = lerp(arm.yRot, mirror * lerp(p[0][1], p[1][1], s), w);
        arm.zRot = lerp(arm.zRot, mirror * lerp(p[0][2], p[1][2], s), w);
    }

    // ---- trail: a smooth white stroke along the swing's arc in the world ----

    // {yaw, pitch} in degrees from where the player looks, at the start and end of each swing's arc.
    // yaw > 0 is to the right, pitch > 0 is up.
    private static final float[][][] ARC = {
            {{75f, 70f}, {-70f, -60f}},
            {{-100f, 5f}, {100f, 5f}},
            {{-70f, -60f}, {75f, 70f}},
    };
    private static final double ARC_RADIUS = 2.0;
    /** How much of the arc the stroke covers behind its head (0..1 of the whole arc). */
    private static final float TAIL = 0.45f;
    /** Widest part of the stroke, in blocks (at its middle; it tapers to points at both ends). */
    private static final double WIDTH = 0.32;
    private static final int SEGMENTS = 28;
    private static final float ALPHA = 0.85f;
    private static final float SWING_VOLUME = 0.22f;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Identifier STROKE = ArcanaStaves.id("textures/misc/swing_stroke.png");

    /** Swing start tick last heard per player, so each swing plays its swish once. */
    private static final Map<Integer, Long> HEARD = new HashMap<>();

    public static void init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(StaffSwing::submitStrokes);
    }

    /** Called every client tick: a quiet swish as each visible swing starts. */
    public static void tickTrails(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            ItemStack stack = player.getMainHandItem();
            Swing swing = current(stack, 0.0f);
            if (swing == null) {
                HEARD.remove(player.getId());
                continue;
            }
            long started = stack.get(ModComponents.STAFF_DATA).swingTick();
            Long heard = HEARD.put(player.getId(), started);
            if (heard == null || heard != started) {
                float pitch = 0.9f + mc.level.getRandom().nextFloat() * 0.25f;
                mc.level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), ModSounds.STAFF_SWING,
                        SoundSource.PLAYERS, SWING_VOLUME, pitch, false);
            }
        }
    }

    /** Where the swing's arc is now, relative to its centre (blocks): drives the tassels (client/TasselPhysics). */
    public static Vec3 arcOffset(Player player, Swing swing) {
        float[][] arc = ARC[swing.pattern()];
        float mirror = player.getMainArm() == HumanoidArm.RIGHT ? 1.0f : -1.0f;
        float s = swing.sweep();
        float yaw = player.getYRot() + mirror * lerp(arc[0][0], arc[1][0], s);
        float pitch = player.getXRot() - lerp(arc[0][1], arc[1][1], s);
        return Vec3.directionFromRotation(pitch, yaw).scale(ARC_RADIUS);
    }

    /** Every frame: one stroke per player mid-swing (only players within render distance are in the list). */
    private static void submitStrokes(LevelSubmitContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        for (Player player : mc.level.players()) {
            Swing swing = current(player.getMainHandItem(), partial);
            if (swing == null || swing.t() < IN) {
                continue;
            }
            float head = swing.sweep();
            // Once the sweep is done the tail catches up with the head, so the stroke draws itself away.
            float out = swing.t() > OUT ? (swing.t() - OUT) / (1.0f - OUT) : 0.0f;
            float tail = Math.max(0.0f, head - TAIL * (1.0f - out));
            if (head - tail < 0.01f) {
                continue;
            }
            float[][] arc = ARC[swing.pattern()];
            float mirror = player.getMainArm() == HumanoidArm.RIGHT ? 1.0f : -1.0f;
            Vec3 centre = player.getEyePosition(partial).add(0.0, -0.25, 0.0).subtract(cam);
            float yaw0 = player.getViewYRot(partial);
            float pitch0 = player.getViewXRot(partial);
            float alpha = ALPHA * (1.0f - out * out);

            Vec3[] inner = new Vec3[SEGMENTS + 1];
            Vec3[] outer = new Vec3[SEGMENTS + 1];
            for (int i = 0; i <= SEGMENTS; i++) {
                float u = (float) i / SEGMENTS;                     // 0 at the tail end, 1 at the head
                float s = tail + (head - tail) * u;
                float yaw = yaw0 + mirror * lerp(arc[0][0], arc[1][0], s);
                float pitch = pitch0 - lerp(arc[0][1], arc[1][1], s);
                Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
                double half = 0.5 * WIDTH * Math.pow(Math.sin(Math.PI * u), 0.85);
                inner[i] = centre.add(dir.scale(ARC_RADIUS - half));
                outer[i] = centre.add(dir.scale(ARC_RADIUS + half));
            }
            int a = Math.round(alpha * 255.0f);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.entityTranslucentEmissive(STROKE),
                    (pose, vc) -> {
                        for (int i = 0; i < SEGMENTS; i++) {
                            float u0 = (float) i / SEGMENTS;
                            float u1 = (float) (i + 1) / SEGMENTS;
                            // Brighter towards the head.
                            int c0 = (Math.round(a * (0.35f + 0.65f * u0)) << 24) | 0xFFFFFF;
                            int c1 = (Math.round(a * (0.35f + 0.65f * u1)) << 24) | 0xFFFFFF;
                            quad(pose, vc, inner[i], outer[i], outer[i + 1], inner[i + 1], u0, u1, c0, c1);
                        }
                    });
        }
    }

    /** One stroke segment, wound to face the camera (at the origin) whatever the render type's culling. */
    private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 in0, Vec3 out0, Vec3 out1, Vec3 in1,
                             float u0, float u1, int c0, int c1) {
        Vec3 n = out0.subtract(in0).cross(in1.subtract(in0));
        boolean flip = n.dot(in0) > 0.0; // the camera is at the origin, so -in0 points at it
        if (flip) {
            n = n.scale(-1.0);
        }
        Vec3 nn = n.lengthSqr() > 1.0e-12 ? n.normalize() : new Vec3(0.0, 1.0, 0.0);
        if (flip) {
            vertex(pose, vc, in1, u1, 0.0f, c1, nn);
            vertex(pose, vc, out1, u1, 1.0f, c1, nn);
            vertex(pose, vc, out0, u0, 1.0f, c0, nn);
            vertex(pose, vc, in0, u0, 0.0f, c0, nn);
        } else {
            vertex(pose, vc, in0, u0, 0.0f, c0, nn);
            vertex(pose, vc, out0, u0, 1.0f, c0, nn);
            vertex(pose, vc, out1, u1, 1.0f, c1, nn);
            vertex(pose, vc, in1, u1, 0.0f, c1, nn);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, float u, float v, int argb, Vec3 n) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(argb)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    // ---- first person: offset of the held staff, start and end of each swing ----

    // {dx, dy, dz, pitch, yaw, roll}: blocks and degrees, applied after the normal held-item placement.
    // dx > 0 is to the right of the screen, dy > 0 up; roll > 0 tips the top of the staff to the left.
    private static final float[][][] HAND = {
            {{0.65f, 0.95f, 0.20f, -75f, 0f, -65f}, {-1.45f, -0.95f, -0.35f, 85f, 0f, 115f}},
            {{-1.55f, 0.10f, -0.30f, 0f, 90f, 105f}, {0.85f, 0.0f, 0.05f, 0f, -85f, -55f}},
            {{-1.45f, -0.95f, -0.35f, 85f, 0f, 115f}, {0.65f, 0.95f, 0.20f, -75f, 0f, -65f}},
    };

    /** Moves the first-person staff through the swing. */
    public static void transformHand(PoseStack pose, HumanoidArm side, Swing swing) {
        float[][] p = HAND[swing.pattern()];
        float s = swing.sweep();
        float w = swing.weight();
        float mirror = side == HumanoidArm.RIGHT ? 1.0f : -1.0f;
        pose.translate(mirror * lerp(p[0][0], p[1][0], s) * w, lerp(p[0][1], p[1][1], s) * w,
                lerp(p[0][2], p[1][2], s) * w);
        pose.rotateDegrees(Axis.XP, lerp(p[0][3], p[1][3], s) * w);
        pose.rotateDegrees(Axis.YP, mirror * lerp(p[0][4], p[1][4], s) * w);
        pose.rotateDegrees(Axis.ZP, mirror * lerp(p[0][5], p[1][5], s) * w);
    }
}
