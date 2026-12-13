package dev.arcana.staves.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.particles.ParticleTypes;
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

    // ---- trail: particles along the swing's arc in the world ----

    // {yaw, pitch} in degrees from where the player looks, at the start and end of each swing's arc.
    // yaw > 0 is to the right, pitch > 0 is up.
    private static final float[][][] ARC = {
            {{75f, 70f}, {-70f, -60f}},
            {{-100f, 5f}, {100f, 5f}},
            {{-70f, -60f}, {75f, 70f}},
    };
    private static final double ARC_RADIUS = 2.0;
    private static final int TRAIL_STEPS = 5;

    /** How far along the arc each swinging player's trail has got, so each tick fills in only the new part. */
    private static final Map<Integer, float[]> TRAIL_DONE = new HashMap<>();

    /** Called every client tick: draws the newest piece of every visible staff swing's trail. */
    public static void tickTrails(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            ItemStack stack = player.getMainHandItem();
            Swing swing = current(stack, 0.0f);
            if (swing == null) {
                TRAIL_DONE.remove(player.getId());
                continue;
            }
            StaffData data = stack.get(ModComponents.STAFF_DATA);
            float[] done = TRAIL_DONE.get(player.getId());
            if (done == null || done[0] != (float) data.swingTick()) {
                done = new float[]{(float) data.swingTick(), 0.0f};
                TRAIL_DONE.put(player.getId(), done);
            }
            float to = swing.sweep();
            float from = done[1];
            if (to <= from) {
                continue;
            }
            float[][] arc = ARC[swing.pattern()];
            float mirror = player.getMainArm() == HumanoidArm.RIGHT ? 1.0f : -1.0f;
            Vec3 centre = player.getEyePosition(1.0f).add(0.0, -0.25, 0.0);
            for (int i = 1; i <= TRAIL_STEPS; i++) {
                float s = from + (to - from) * i / TRAIL_STEPS;
                float yaw = player.getYRot() + mirror * lerp(arc[0][0], arc[1][0], s);
                float pitch = player.getXRot() - lerp(arc[0][1], arc[1][1], s);
                Vec3 at = centre.add(Vec3.directionFromRotation(pitch, yaw).scale(ARC_RADIUS));
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0.0, 0.0, 0.0);
                if (s >= 0.5f && done[1] < 0.5f && i == TRAIL_STEPS / 2) {
                    // One sword-style crescent at the middle of the arc.
                    mc.level.addParticle(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 0.0, 0.0, 0.0);
                }
            }
            done[1] = to;
        }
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
