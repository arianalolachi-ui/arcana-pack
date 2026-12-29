package dev.arcana.staves.cast;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Small adapters so version-sensitive Minecraft calls live in one place. How each bolt looks: {@link BoltLook}. */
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

    /** True for bolts drawn as small lightning by the clients (client/SparkArcs) instead of particles. */
    static boolean lightning(String key) {
        return "spark".equals(key) || "storm".equals(key);
    }

    /** Colour of the flash where a trigger releases a payload of this spell, and of its aim preview. */
    public static int releaseColour(String key) {
        return BoltLook.of(key).colour();
    }

    /** Burst where a trigger releases a payload of this spell (spark bolts: electric sparks). */
    static ParticleOptions releaseBurst(String key) {
        return "spark".equals(key) ? ParticleTypes.ELECTRIC_SPARK : BoltLook.of(key).trail();
    }
}
