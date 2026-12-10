package dev.arcana.staves.cast;

import dev.arcana.staves.engine.StaffTier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Small adapters so version-sensitive Minecraft calls live in one place. */
final class McUtil {
    private McUtil() {
    }

    // Checked against the 26.3 jar: Vec3 has public final fields x, y, z and accessor methods x(), y(), z().
    static double x(Vec3 v) {
        return v.x;
    }

    static double y(Vec3 v) {
        return v.y;
    }

    static double z(Vec3 v) {
        return v.z;
    }

    /** Maps the engine's particle keys to vanilla particles. */
    static ParticleOptions particle(String key) {
        return switch (key) {
            case "flame" -> ParticleTypes.FLAME;
            case "arcane" -> ParticleTypes.WITCH;
            case "spark" -> ParticleTypes.ELECTRIC_SPARK;
            case "frost" -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.CRIT;
        };
    }

    /** Ambient sparkle around a held staff; null for tiers that have none. */
    static ParticleOptions ambient(StaffTier tier) {
        return switch (tier) {
            case APPRENTICE, ADEPT -> null;
            case MASTER -> ParticleTypes.ENCHANT;
            case ARCHMAGE -> ParticleTypes.WITCH;
            case CELESTIAL -> ParticleTypes.END_ROD;
        };
    }
}
