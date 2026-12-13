package dev.arcana.staves.client;

import dev.arcana.staves.cast.StaffGeometry;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The faint sparkle around a held staff's crystal (Master, Archmage and Celestial tiers), spawned on each client
 * (no server packets) at where the crystal is drawn:
 * <ul>
 *   <li>your own staff in first person: the crystal's place on screen, worked out from the staff's first-person hold
 *       transform (item model display + vanilla arm offset), turned into a point in front of the camera;</li>
 *   <li>third person and other players: the staff's head beside the body.</li>
 * </ul>
 * In first person the held staff is drawn over the world, so sparkles right on the crystal hide behind it; the small
 * spread puts most of them around its edge. Skipped during a cast swing (the swing has its own trail).
 */
public final class StaffAmbient {

    /** Every N client ticks, one sparkle per staff-holding player in range. */
    private static final int INTERVAL = 3;
    private static final double RANGE_SQR = 32.0 * 32.0;

    /** Scatter around the crystal (blocks). Positions come from StaffGeometry, shared with where bolts leave. */
    private static final double FP_SPREAD = 0.06;
    private static final double TP_SPREAD = 0.10;

    /** Celestial: a small white glow (much smaller than the end-rod sparkle it replaces). */
    private static final ParticleOptions CELESTIAL_GLOW = new DustParticleOptions(0xF4F8FF, 0.35f);

    private StaffAmbient() {
    }

    private static ParticleOptions particle(StaffTier tier) {
        return switch (tier) {
            case APPRENTICE, ADEPT -> null;
            case MASTER -> ParticleTypes.ENCHANT;
            case ARCHMAGE -> ParticleTypes.WITCH;
            case CELESTIAL -> CELESTIAL_GLOW;
        };
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.getGameTime() % INTERVAL != 0) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 viewer = mc.player.position();
        for (Player player : mc.level.players()) {
            if (!(player.getMainHandItem().getItem() instanceof StaffItem staff)) {
                continue;
            }
            ParticleOptions particle = particle(staff.tier());
            if (particle == null || player.position().distanceToSqr(viewer) > RANGE_SQR
                    || StaffSwing.current(player.getMainHandItem()) != null) {
                continue;
            }
            boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
            Vec3 at = firstPerson ? StaffGeometry.crystalFirstPerson(player, 1.0f) : StaffGeometry.crystalThirdPerson(player);
            double spread = firstPerson ? FP_SPREAD : TP_SPREAD;
            mc.level.addParticle(particle,
                    at.x + (r.nextDouble() - 0.5) * 2 * spread,
                    at.y + (r.nextDouble() - 0.5) * 2 * spread,
                    at.z + (r.nextDouble() - 0.5) * 2 * spread,
                    0.0, 0.004, 0.0);
        }
    }
}
