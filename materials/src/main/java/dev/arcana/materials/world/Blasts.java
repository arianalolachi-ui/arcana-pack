package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.MaterialSim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What black powder going off does outside the grid: it hurts and pushes who stands close, and makes a flash and a
 * bang. The simulation itself turns the powder to flame and cracks the earth around it. One pass per tick however much
 * powder burns, so a big heap costs no more than a small one.
 */
final class Blasts {
    /** Our points (players have 100), from one cell of powder at no distance. */
    private static final double DAMAGE = 5.0;
    private static final double REACH = 2.5;
    /** At most this many cells of powder count against one creature in one tick. */
    private static final double MOST = 4.0;
    private static final double PUSH = 0.25;
    private static final int FLASHES = 8;

    private Blasts() {
    }

    static void play(ServerLevel level, MaterialSim sim) {
        int count = sim.blastCount();
        Vec3[] at = new Vec3[count];
        AABB all = null;
        for (int n = 0; n < count; n++) {
            at[n] = new Vec3(sim.blast(n, 0) + 0.5, sim.blast(n, 1) + 0.5, sim.blast(n, 2) + 0.5);
            AABB one = new AABB(at[n], at[n]);
            all = all == null ? one : all.minmax(one);
        }
        for (LivingEntity creature : level.getEntitiesOfClass(LivingEntity.class, all.inflate(REACH))) {
            Vec3 body = creature.getBoundingBox().getCenter();
            double felt = 0;
            Vec3 push = Vec3.ZERO;
            for (Vec3 blast : at) {
                double share = 1 - Math.sqrt(creature.getBoundingBox().distanceToSqr(blast)) / REACH;
                if (share > 0) {
                    felt += share;
                    push = push.add(body.subtract(blast).normalize().scale(share));
                }
            }
            if (felt > 0) {
                double strength = Math.min(felt, MOST);
                if (ModDamage.hurt(level, creature, ModDamage.BLACK_POWDER, DAMAGE * strength)) {
                    creature.push(push.normalize().scale(PUSH * strength));
                    creature.syncVelocity = true;
                }
            }
        }
        for (int n = 0; n < Math.min(count, FLASHES); n++) {
            Vec3 p = at[n * count / Math.min(count, FLASHES)];
            level.sendParticles(ParticleTypes.EXPLOSION, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0);
        }
        Vec3 p = at[0];
        level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                Math.min(2F, 0.5F + count * 0.1F), 1.3F - level.getRandom().nextFloat() * 0.3F);
    }
}
