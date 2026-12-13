package dev.arcana.staves.cast;

import dev.arcana.staves.engine.StaffTier;
import net.minecraft.core.particles.DustParticleOptions;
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

    /** Light blue glow along a spark bolt's path. */
    private static final ParticleOptions SPARK_GLOW = new DustParticleOptions(0x7FD8FF, 0.7f);

    /** Thin pale filaments of a spark bolt's static: the strand, and its brighter forked tips. */
    static final ParticleOptions STATIC_STRAND = new DustParticleOptions(0xB8ECFF, 0.32f);
    static final ParticleOptions STATIC_TIP = new DustParticleOptions(0xF2FBFF, 0.45f);

    /** True for bolts that crackle with plasma-globe static filaments (see Bolt#crackle). */
    static boolean crackles(String key) {
        return "spark".equals(key);
    }

    /** Maps the engine's particle keys to vanilla particles: the main particle along a bolt's path. */
    static ParticleOptions particle(String key) {
        return switch (key) {
            case "flame" -> ParticleTypes.FLAME;
            case "arcane" -> ParticleTypes.WITCH;
            case "spark" -> SPARK_GLOW;
            case "frost" -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.CRIT;
        };
    }

    /**
     * A second particle scattered around the path for character (the spark bolt's crackling static), or null.
     * It is sent with a little spread and speed so it jitters off the line.
     */
    static ParticleOptions accent(String key) {
        return switch (key) {
            case "spark" -> ParticleTypes.ELECTRIC_SPARK;
            default -> null;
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
