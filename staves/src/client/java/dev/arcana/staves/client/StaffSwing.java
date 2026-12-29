package dev.arcana.staves.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.registry.ModSounds;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import com.mojang.math.Axis;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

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
 * <p>Each swing draws a smooth white stroke behind the staff's crystal (thick in the middle, tapering at both ends) and
 * plays a quiet swish. The stroke has no shape of its own: it is where the crystal has just been. The mixins that pose
 * the hand (first person) or arm (third person) say how they do it ({@link Held}); when the staff's mesh is drawn, that
 * same pose is worked out for earlier moments of the swing (MeshStaffRenderer calls {@link #submitStroke}). So the
 * line fits every model, view, hand and player, and still does when the angles below, the hold or a mesh change.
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
        poseArm(arm, side, swing.pattern(), swing.sweep(), swing.weight());
    }

    private static void poseArm(ModelPart arm, HumanoidArm side, int pattern, float s, float w) {
        float[][] p = ARM[pattern];
        float mirror = side == HumanoidArm.RIGHT ? 1.0f : -1.0f;
        arm.xRot = lerp(arm.xRot, lerp(p[0][0], p[1][0], s), w);
        arm.yRot = lerp(arm.yRot, mirror * lerp(p[0][1], p[1][1], s), w);
        arm.zRot = lerp(arm.zRot, mirror * lerp(p[0][2], p[1][2], s), w);
    }

    // ---- trail: a smooth white stroke along the way the crystal came ----

    /**
     * How the staff that is about to be drawn is held while it swings.
     *
     * @param holder      entity id
     * @param now         the hand or arm the staff hangs on, as posed right now (camera-relative, as it is drawn)
     * @param path        the same hand or arm at other moments of the swing
     * @param firstPerson drawn in the first-person hand: its space is the view's, not the world's
     */
    private record Held(int holder, Swing swing, Matrix4f now, Path path, boolean firstPerson) {
    }

    private interface Path {
        /** At this point (0..1) of the sweep, with the swing's pose this strong (1, or less on the way back). */
        Matrix4f at(float sweep, float weight);
    }

    /** Set just before a swinging staff is drawn, taken when it is. Render thread only. */
    private static Held held;

    /** Where each swinging player's crystal is, seen from the shoulder (or the camera): a direction in world axes. */
    private static final Map<Integer, Vec3> REACH = new HashMap<>();

    /** How much of the sweep the stroke covers behind its head (0..1 of the whole sweep). */
    private static final float TAIL = 0.45f;
    /** Widest part of the stroke, as a share of the crystal's distance from the shoulder (or the camera). */
    private static final float WIDTH = 0.16f;
    /** The swing's reach as the tassels feel it, in blocks. */
    private static final double TASSEL_REACH = 2.0;
    private static final int SEGMENTS = 28;
    /** How many of them are for the crystal's way back, once the sweep is done. */
    private static final int RETURN_SEGMENTS = 8;
    private static final float ALPHA = 0.85f;
    private static final float SWING_VOLUME = 0.22f;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Identifier STROKE = ArcanaStaves.id("textures/misc/swing_stroke.png");

    /** Swing start tick last heard per player, so each swing plays its swish once. */
    private static final Map<Integer, Long> HEARD = new HashMap<>();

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
                REACH.remove(player.getId());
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

    /**
     * Where the swing has the crystal now, relative to the shoulder, in blocks: drives the tassels
     * (client/TasselPhysics). Taken from the last time the staff was drawn; zero if it isn't.
     */
    public static Vec3 arcOffset(Player player) {
        return REACH.getOrDefault(player.getId(), Vec3.ZERO).scale(TASSEL_REACH);
    }

    /** Third person: this arm is about to hold a staff out. {@code pose} is the body's, before the arm. */
    public static <S extends EntityRenderState> void holdInArm(PoseStack pose, S state, ItemStack stack,
                                                               HumanoidArm side, EntityModel<S> model) {
        held = null;
        Swing swing = current(stack);
        if (swing == null || !(state instanceof HumanoidRenderState body) || side != body.mainArm
                || !(model instanceof HumanoidModel<?> humanoid) || !(model instanceof ArmedModel<?>)) {
            return;
        }
        @SuppressWarnings("unchecked")
        ArmedModel<S> armed = (ArmedModel<S>) model;
        Matrix4f body0 = new Matrix4f(pose.last().pose());
        ModelPart arm = humanoid.getArm(side);
        PoseStack posed = new PoseStack();
        posed.last().pose().set(body0);
        armed.translateToHand(state, side, posed);
        float back = 1.0f - swing.weight();
        Path path = (s, w) -> {
            float x = arm.xRot, y = arm.yRot, z = arm.zRot;
            // The arm is part swing, part its normal pose. For a weaker or stronger mix: the pure swing pose, and then
            // as much of what sets the arm apart from it now as that mix has.
            poseArm(arm, side, swing.pattern(), s, 1.0f);
            float mix = back > 0.0f ? (1.0f - w) / back : 0.0f;
            arm.xRot += (x - arm.xRot) * mix;
            arm.yRot += (y - arm.yRot) * mix;
            arm.zRot += (z - arm.zRot) * mix;
            PoseStack at = new PoseStack();
            at.last().pose().set(body0);
            armed.translateToHand(state, side, at);
            arm.xRot = x;
            arm.yRot = y;
            arm.zRot = z;
            return at.last().pose();
        };
        int id = state instanceof AvatarRenderState player ? player.id : -1;
        held = new Held(id, swing, posed.last().pose(), path, false);
    }

    /** The held staff has been drawn, or won't be. */
    public static void letGo() {
        held = null;
    }

    /**
     * Called as a staff is drawn, with the matrix it is drawn with: if it is the one that swings, draws the stroke
     * behind its crystal, into the same pass (so in first person with the hand's own projection).
     *
     * @param crystal the crystal's centre in the item model's space
     */
    public static void submitStroke(Matrix4f drawn, Vector3f crystal, SubmitNodeCollector collector) {
        Held h = held;
        held = null;
        if (h == null) {
            return;
        }
        // The crystal as the hand carries it: what comes after the hand (hold transform, model) stays the same.
        Vector3f inHand = new Matrix4f(h.now()).invert().transformPosition(drawn.transformPosition(crystal, new Vector3f()));
        Vector3f shoulder = h.firstPerson() ? new Vector3f() : h.now().transformPosition(new Vector3f());
        Vector3f reach = h.now().transformPosition(inHand, new Vector3f()).sub(shoulder).normalize();
        if (h.firstPerson()) {
            reach.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        }
        REACH.put(h.holder(), new Vec3(reach.x, reach.y, reach.z));

        Swing swing = h.swing();
        float head = swing.sweep();
        // Once the sweep is done the tail catches up with the head, so the stroke draws itself away. The head stays on
        // the crystal, which is then on its way back to the normal pose.
        float out = swing.t() > OUT ? (swing.t() - OUT) / (1.0f - OUT) : 0.0f;
        float tail = Math.max(0.0f, head - TAIL * (1.0f - out));
        if (swing.t() < IN || head - tail + out < 0.01f) {
            return;
        }
        Vector3f[] way = new Vector3f[SEGMENTS + 1]; // the tail end first, the head last
        float[] along = new float[SEGMENTS + 1];
        int sweeping = out > 0.0f ? SEGMENTS - RETURN_SEGMENTS : SEGMENTS;
        for (int i = 0; i <= SEGMENTS; i++) {
            float s = Math.min(1.0f, tail + (head - tail) * i / sweeping);
            float w = i <= sweeping ? 1.0f : 1.0f - out * (i - sweeping) / RETURN_SEGMENTS;
            way[i] = h.path().at(s, w).transformPosition(inHand, new Vector3f());
            along[i] = i == 0 ? 0.0f : along[i - 1] + way[i].distance(way[i - 1]);
        }
        if (along[SEGMENTS] < 1.0e-4f) {
            return;
        }
        Vec3[] inner = new Vec3[SEGMENTS + 1];
        Vec3[] outer = new Vec3[SEGMENTS + 1];
        Vector3f across = new Vector3f();
        for (int i = 0; i <= SEGMENTS; i++) {
            float u = along[i] /= along[SEGMENTS]; // the last one comes last, so it is still the whole length here
            // Flat to the camera, which is at the origin; never flipping over where the crystal turns back.
            Vector3f side = new Vector3f(way[Math.min(i + 1, SEGMENTS)]).sub(way[Math.max(i - 1, 0)]).cross(way[i]);
            if (side.lengthSquared() > 1.0e-12f) {
                across = side.normalize(side.dot(across) < 0.0f ? -1.0f : 1.0f);
            }
            float half = 0.5f * WIDTH * way[i].distance(shoulder) * (float) Math.pow(Math.sin(Math.PI * u), 0.85);
            inner[i] = new Vec3(way[i].x - across.x * half, way[i].y - across.y * half, way[i].z - across.z * half);
            outer[i] = new Vec3(way[i].x + across.x * half, way[i].y + across.y * half, way[i].z + across.z * half);
        }
        int a = Math.round(ALPHA * (1.0f - out * out) * 255.0f);
        // "eyes" is Minecraft's unlit light: white from every side.
        collector.submitCustomGeometry(new PoseStack(), RenderTypes.eyes(STROKE), (pose, vc) -> {
            for (int i = 0; i < SEGMENTS; i++) {
                float u0 = along[i];
                float u1 = along[i + 1];
                // Brighter towards the head.
                int c0 = (Math.round(a * (0.35f + 0.65f * u0)) << 24) | 0xFFFFFF;
                int c1 = (Math.round(a * (0.35f + 0.65f * u1)) << 24) | 0xFFFFFF;
                quad(pose, vc, inner[i], outer[i], outer[i + 1], inner[i + 1], u0, u1, c0, c1);
            }
        });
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
    public static void transformHand(PoseStack pose, HumanoidArm side, Player player) {
        held = null;
        Swing swing = current(player.getMainHandItem());
        if (swing == null) {
            return;
        }
        Matrix4f rest = new Matrix4f(pose.last().pose());
        transformHand(pose, side, swing.pattern(), swing.sweep(), swing.weight());
        held = new Held(player.getId(), swing, new Matrix4f(pose.last().pose()), (s, w) -> {
            PoseStack at = new PoseStack();
            at.last().pose().set(rest);
            transformHand(at, side, swing.pattern(), s, w);
            return at.last().pose();
        }, true);
    }

    private static void transformHand(PoseStack pose, HumanoidArm side, int pattern, float s, float w) {
        float[][] p = HAND[pattern];
        float mirror = side == HumanoidArm.RIGHT ? 1.0f : -1.0f;
        pose.translate(mirror * lerp(p[0][0], p[1][0], s) * w, lerp(p[0][1], p[1][1], s) * w,
                lerp(p[0][2], p[1][2], s) * w);
        pose.rotateDegrees(Axis.XP, lerp(p[0][3], p[1][3], s) * w);
        pose.rotateDegrees(Axis.YP, mirror * lerp(p[0][4], p[1][4], s) * w);
        pose.rotateDegrees(Axis.ZP, mirror * lerp(p[0][5], p[1][5], s) * w);
    }
}
