package dev.arcana.bestiary.entity;

import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/** Steers the enemies that fly: straight at the next point of their path, and hovering when there is none. */
final class FlyControl extends MoveControl<ArcanaEnemy> {

    /** Blocks a tick at a pace of 1, which is a player's walk. */
    private static final double WALK = 0.216;
    /** How quickly it takes up a new course. */
    private static final double TURN = 0.2;
    private static final double HOVER_DRAG = 0.8;
    private static final double BOB = 0.004;
    /** With a jetpack it comes down when it has nowhere to go. */
    private static final double SINK = 0.05;
    private static final double SINK_MAX = 0.4;
    private static final double LAND_DRAG = 0.6;

    FlyControl(ArcanaEnemy enemy) {
        super(enemy);
    }

    @Override
    public void tick() {
        boolean go = operation == Operation.MOVE_TO;
        operation = Operation.WAIT;
        if (mob.isLunging() || mob.isRushing()) {
            return;
        }
        Vec3 v = mob.getDeltaMovement();
        Vec3 to = new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
        if (go && to.lengthSqr() > 0.01) {
            Vec3 want = to.normalize().scale(WALK * mob.kind().stats().speed() * speedModifier);
            mob.setDeltaMovement(v.lerp(want, TURN));
            if (to.horizontalDistanceSqr() > 0.01) {
                float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0f;
                mob.setYRot(rotlerp(mob.getYRot(), yaw, 20.0f));
            }
        } else if (mob.kind().jets()) {
            mob.setDeltaMovement(v.x * LAND_DRAG, Math.max(v.y - SINK, -SINK_MAX), v.z * LAND_DRAG);
        } else {
            mob.setDeltaMovement(v.scale(HOVER_DRAG).add(0.0, Math.cos(mob.tickCount * 0.12) * BOB, 0.0));
        }
    }
}
