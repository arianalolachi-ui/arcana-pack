package dev.arcana.staves.cast;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Small adapters so version-sensitive Minecraft calls live in one place. */
public final class McUtil {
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
    private static final ParticleOptions BOUNCE_GLOW = new DustParticleOptions(0xC8FF5A, 0.8f);
    private static final ParticleOptions DIG_DUST = new DustParticleOptions(0xB08850, 0.9f);
    /** Teleport bolt trail. Not the vanilla portal particle: that one floats up to a block above where it starts. */
    private static final ParticleOptions TELEPORT_GLOW = new DustParticleOptions(0x9B5CFF, 1.0f);

    /** True for bolts drawn as small lightning by the clients (client/SparkArcs) instead of particles. */
    static boolean lightning(String key) {
        return "spark".equals(key);
    }

    /** Maps the engine's particle keys to vanilla particles: the main particle along a bolt's path. */
    static ParticleOptions particle(String key) {
        return switch (key) {
            case "flame" -> ParticleTypes.FLAME;
            case "arcane" -> ParticleTypes.WITCH;
            case "spark" -> SPARK_GLOW;
            case "frost" -> ParticleTypes.SNOWFLAKE;
            case "arrow" -> ParticleTypes.END_ROD;
            case "bounce" -> BOUNCE_GLOW;
            case "bomb" -> ParticleTypes.SMOKE;
            case "dig" -> DIG_DUST;
            case "teleport" -> TELEPORT_GLOW;
            default -> ParticleTypes.CRIT;
        };
    }

    /**
     * A second particle scattered around the path for character (the spark bolt's crackling static), or null.
     * It is sent with a little spread and speed so it jitters off the line.
     */
    /** Blocks between trail particles: flames are bright and large, so fire bolts get a sparse trail. */
    static double trailSpacing(String key) {
        return switch (key) {
            case "flame" -> 1.6;
            case "arrow", "bomb" -> 0.9;
            default -> 0.6;
        };
    }

    /** Colour of the flash where a trigger releases a payload of this spell. */
    public static int releaseColour(String key) {
        return switch (key) {
            case "spark" -> 0xB39CFF;
            case "flame" -> 0xFF9A3C;
            case "arcane" -> 0xD07CFF;
            case "frost" -> 0xA8E8FF;
            case "arrow" -> 0xE8F4FF;
            case "bounce" -> 0xC8FF5A;
            case "bomb" -> 0xFFB040;
            case "dig" -> 0xB08850;
            case "teleport" -> 0x9B5CFF;
            default -> 0xFFFFFF;
        };
    }

    /** Burst where a trigger releases a payload of this spell (spark bolts: electric sparks). */
    static ParticleOptions releaseBurst(String key) {
        return "spark".equals(key) ? ParticleTypes.ELECTRIC_SPARK : particle(key);
    }

    /** Particles in an impact burst. */
    static int impactCount(String key) {
        return "flame".equals(key) ? 4 : 10;
    }

    static ParticleOptions accent(String key) {
        return switch (key) {
            case "spark" -> ParticleTypes.ELECTRIC_SPARK;
            case "saw" -> ParticleTypes.CRIT;
            default -> null;
        };
    }
}
