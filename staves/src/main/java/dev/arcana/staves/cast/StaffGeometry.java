package dev.arcana.staves.cast;

import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where a held staff's crystal is, shared by the server (where bolts leave) and the client (the crystal sparkle), so
 * the two can't drift apart. Offsets come from the staff models' hold transforms; every tier's crystal sits at the
 * same place on the model (GEM_K in tools/generate_assets.py).
 */
public final class StaffGeometry {

    /** First person, relative to the camera (blocks): right, up, forward. */
    private static final double FP_RIGHT = 0.63;
    private static final double FP_UP = -0.02;
    private static final double FP_FORWARD = 0.54;

    /** Third person, relative to the body (blocks): right of centre, height above the feet, in front. */
    private static final double TP_RIGHT = 0.35;
    private static final double TP_UP = 0.92;
    private static final double TP_FORWARD = 0.88;
    /** Crouching tips the staff's head down: how much lower it is then, and how much closer. */
    private static final double CROUCH_DROP = 0.62;
    private static final double CROUCH_BACK = 0.21;

    /** How far the aim ray looks for what the crosshair is on. */
    private static final double AIM_RANGE = 64.0;

    private StaffGeometry() {
    }

    private static double side(Player player) {
        return player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0;
    }

    /** The crystal as the holder sees it in first person: fixed to the camera, so it follows look up and down. */
    public static Vec3 crystalFirstPerson(Player player, float partial) {
        Vec3 look = player.getViewVector(partial);
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize(); // looking straight up/down
        Vec3 up = right.cross(look);
        return player.getEyePosition(partial)
                .add(right.scale(FP_RIGHT * side(player))).add(up.scale(FP_UP)).add(look.scale(FP_FORWARD));
    }

    /** The crystal as others see it (and the holder in third person): beside the body, turned with it. */
    public static Vec3 crystalThirdPerson(Player player) {
        double yaw = Math.toRadians(player.yBodyRot);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = forward.cross(new Vec3(0, 1, 0)).normalize();
        double height = TP_UP - (player.isCrouching() ? CROUCH_DROP : 0.0);
        double ahead = TP_FORWARD - (player.isCrouching() ? CROUCH_BACK : 0.0);
        return player.position().add(right.scale(TP_RIGHT * side(player))).add(0, height, 0)
                .add(forward.scale(ahead));
    }

    /**
     * Where a cast leaves the staff: the first-person crystal (the caster watches their own bolts most), pulled back
     * to the eye side of any wall the staff pokes into, so a bolt never starts inside a block.
     */
    public static Vec3 castOrigin(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 crystal = crystalFirstPerson(player, 1.0f);
        HitResult hit = player.level().clip(new ClipContext(eye, crystal, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) {
            return crystal;
        }
        Vec3 back = hit.getLocation().subtract(eye);
        return eye.add(back.scale(Math.max(0.0, (back.length() - 0.05) / Math.max(back.length(), 1.0e-6))));
    }

    /**
     * The direction from {@code origin} to what the crosshair is on (the first block along the look, or a point
     * {@link #AIM_RANGE} out), so bolts leave the crystal and still land where the player aims.
     */
    public static Vec3 aimFrom(Player player, Vec3 origin) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 far = eye.add(look.scale(AIM_RANGE));
        HitResult hit = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
        Vec3 dir = target.subtract(origin);
        // Aim point at or behind the crystal (a wall right in the face): just fire along the look.
        return dir.lengthSqr() < 0.25 || dir.dot(look) <= 0 ? look : dir.normalize();
    }
}
