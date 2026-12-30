package dev.arcana.staves.cast;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Turning shots away from a point: a projectile's shield and a staff's ward. */
final class Wards {

    private Wards() {
    }

    /**
     * Sends shots back that come within {@code radius} of {@code at} during the next tick.
     *
     * @param moves  what the point itself moves in that tick
     * @param facing it only covers the side this points to, as far as {@code cos} says (-1 = all round)
     * @param most   it turns no more than this many
     * @return how many it turned
     */
    static int turn(ServerLevel level, Vec3 at, Vec3 moves, double radius, Vec3 facing, double cos, int most,
                    List<AirBolt> shots) {
        int turned = 0;
        for (AirBolt shot : shots) {
            Vec3 from = shot.pos().subtract(at);
            Vec3 v = shot.velocity();
            Vec3 step = v.subtract(moves);
            double t = step.lengthSqr() < 1.0e-6 ? 0.0 : Math.clamp(-from.dot(step) / step.lengthSqr(), 0.0, 1.0);
            Vec3 off = from.normalize();
            // What flies away from it already is left alone.
            if (turned < most && from.add(step.scale(t)).length() <= radius && off.dot(facing) >= cos && v.dot(off) < 0.0) {
                turned++;
                shot.redirect(shot.pos(), v.subtract(off.scale(2.0 * v.dot(off))));
                level.sendParticles(ParticleTypes.END_ROD, shot.pos().x, shot.pos().y, shot.pos().z, 8, 0.1, 0.1, 0.1, 0.1);
            }
        }
        return turned;
    }
}
