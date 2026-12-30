package dev.arcana.staves.cast;

import dev.arcana.staves.registry.ModParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

import java.util.HashMap;
import java.util.Map;

/**
 * How a bolt looks, by its particle key ({@code BoltParams.particle}). Minecraft's own particles, or our
 * {@link ModParticles#GLOW} in our own colours.
 *
 * @param trail   the main particle along its path
 * @param spacing blocks between trail particles: bright, large ones get a sparse trail
 * @param colour  its colour in the aim preview and in the flash where a trigger releases it (0xRRGGBB)
 * @param accent  a second particle scattered round the path, or null
 * @param burst   particles where it hits
 */
record BoltLook(ParticleOptions trail, double spacing, int colour, ParticleOptions accent, int burst) {

    private static final Map<String, BoltLook> LOOKS = new HashMap<>();
    private static final BoltLook OTHER = new BoltLook(ParticleTypes.CRIT, 0.6, 0xFFFFFF, null, 10);

    private static final BoltLook NOTE = new BoltLook(ParticleTypes.NOTE, 2.0, 0xC8F0C8, null, 0);

    static {
        put("spark", glow(0x7FD8FF, 0.09f), 0.6, 0xB39CFF, ParticleTypes.ELECTRIC_SPARK, 10);
        put("flame", ParticleTypes.FLAME, 1.6, 0xFF9A3C, null, 4);
        put("arcane", ParticleTypes.WITCH, 0.6, 0xD07CFF, null, 10);
        put("frost", ParticleTypes.SNOWFLAKE, 0.6, 0xA8E8FF, null, 10);
        put("arrow", ParticleTypes.END_ROD, 0.9, 0xE8F4FF, null, 10);
        put("bounce", glow(0xC8FF5A, 0.10f), 0.6, 0xC8FF5A, null, 10);
        put("bomb", ParticleTypes.SMOKE, 0.9, 0xFFB040, null, 10);
        put("dig", glow(0xB08850, 0.12f), 0.6, 0xB08850, null, 10);
        // Not Minecraft's portal particle: that one floats up to a block above where it starts.
        put("teleport", glow(0x9B5CFF, 0.13f), 0.6, 0x9B5CFF, null, 10);
        put("saw", ParticleTypes.CRIT, 0.6, 0xFFFFFF, ParticleTypes.CRIT, 10);
        put("hammer", glow(0xFFC46A, 0.17f), 0.35, 0xFFC46A, glow(0xFFF3D6, 0.09f), 14);
        put("crackle", glow(0xFFE84D, 0.10f), 0.3, 0xFFE84D, ParticleTypes.ELECTRIC_SPARK, 8);
        put("bubble", glow(0x7FF0E4, 0.14f), 0.5, 0x7FF0E4, glow(0xE6FFFC, 0.07f), 10);
        put("skip", glow(0x46F09A, 0.18f), 0.4, 0x46F09A, glow(0xD8FFE8, 0.09f), 12);
        put("splinter", glow(0xE6B8FF, 0.09f), 0.4, 0xE6B8FF, null, 6);
        put("gust", ParticleTypes.CLOUD, 0.9, 0xDDE8EE, glow(0xF4FAFC, 0.12f), 12);
        put("quarrel", glow(0xC9A06A, 0.08f), 0.25, 0xC9A06A, null, 6);
        put("lance", glow(0xFFF0A0, 0.20f), 0.25, 0xFFF0A0, ParticleTypes.END_ROD, 16);
        put("stick", glow(0xFF4A3A, 0.13f), 0.5, 0xFF4A3A, ParticleTypes.SMOKE, 8);
        put("glimmer", glow(0xF08CFF, 0.10f), 0.4, 0xF08CFF, glow(0xFFE6FF, 0.05f), 14);
        put("crystal", glow(0x4FE3FF, 0.16f), 0.5, 0x4FE3FF, glow(0xFFFFFF, 0.06f), 10);
        put("sleeper", glow(0xA06CFF, 0.16f), 0.5, 0xA06CFF, glow(0xFFFFFF, 0.06f), 10);
        put("comet", glow(0xFF9A4A, 0.20f), 0.25, 0xFF9A4A, ParticleTypes.SMOKE, 12);
        put("star", glow(0xFF7A2E, 0.42f), 0.3, 0xFF7A2E, ParticleTypes.FLAME, 20);
        put("hallowed", glow(0xFFF6C0, 0.30f), 0.4, 0xFFF6C0, ParticleTypes.END_ROD, 20);
        put("void", glow(0x7A4AFF, 0.45f), 0.3, 0x7A4AFF, ParticleTypes.REVERSE_PORTAL, 24);
        put("overflow", glow(0xF4F8FF, 0.45f), 0.3, 0xF4F8FF, ParticleTypes.END_ROD, 24);
        put("disc", glow(0xC8D4E0, 0.14f), 0.25, 0xC8D4E0, ParticleTypes.CRIT, 8);
        put("swell", glow(0x5AE8C8, 0.20f), 0.4, 0x5AE8C8, null, 14);
        put("hex", glow(0xB03AE0, 0.18f), 0.35, 0xB03AE0, ParticleTypes.WITCH, 12);
        put("whirl", glow(0xD88CFF, 0.12f), 0.35, 0xD88CFF, null, 6);
        put("light", glow(0xFFFBE0, 0.20f), 0.35, 0xFFFBE0, ParticleTypes.END_ROD, 16);
        put("storm", glow(0x8CB8FF, 0.24f), 0.5, 0x8CB8FF, ParticleTypes.ELECTRIC_SPARK, 16);
        put("ray", glow(0xFF6A8A, 0.10f), 0.2, 0xFF6A8A, null, 8);
        put("great_ray", glow(0xFF5A7A, 0.34f), 0.3, 0xFF5A7A, glow(0xFFFFFF, 0.14f), 16);
        put("leap", glow(0x9AF0FF, 0.13f), 0.25, 0x9AF0FF, ParticleTypes.ELECTRIC_SPARK, 10);
        put("grave", glow(0xFF4A5A, 0.16f), 0.5, 0xFF4A5A, null, 8);
        put("rime", glow(0xA8E8FF, 0.13f), 0.5, 0xA8E8FF, ParticleTypes.SNOWFLAKE, 10);
        put("barrier", glow(0x6CFFB0, 0.24f), 0.4, 0x6CFFB0, null, 10);
        put("goose", glow(0xF4F4EA, 0.3f), 0.35, 0xF4F4EA, glow(0xFF9A3A, 0.16f), 10);
        put("elk", glow(0xB07A50, 0.4f), 0.4, 0xB07A50, glow(0xFF7A3A, 0.16f), 14);
        put("fish", glow(0x9AE0FF, 0.36f), 0.4, 0x9AE0FF, glow(0xFFFFFF, 0.14f), 8);
        put("shell", glow(0xFFF0D0, 0.2f), 0.4, 0xFFF0D0, null, 12);
        put("passing", glow(0xC89AFF, 0.2f), 0.3, 0xC89AFF, null, 12);
        put("water", glow(0x4A90F0, 0.24f), 0.4, 0x4A90F0, null, 14);
        put("oil", glow(0x8A6A3A, 0.24f), 0.4, 0x8A6A3A, null, 14);
        put("blood", glow(0xD02A38, 0.24f), 0.4, 0xD02A38, null, 14);
        put("acid", glow(0xB8F03A, 0.24f), 0.4, 0xB8F03A, null, 14);
        put("sludge", glow(0x4FBF5A, 0.24f), 0.4, 0x4FBF5A, null, 14);
        put("ooze", glow(0xC87AE8, 0.24f), 0.4, 0xC87AE8, null, 14);
        put("earth", glow(0x9A7048, 0.24f), 0.4, 0x9A7048, null, 14);
        put("smoke", glow(0xA0A0A8, 0.24f), 0.4, 0xA0A0A8, null, 14);
        put("lava", glow(0xFF7A2A, 0.24f), 0.4, 0xFF7A2A, null, 14);
        put("vacuum", glow(0xD8E8FF, 0.24f), 0.4, 0xD8E8FF, null, 14);
        put("dark", glow(0x7A1AB8, 0.30f), 0.4, 0x7A1AB8, ParticleTypes.SMOKE, 10);
        put("shield", glow(0x7AC8FF, 0.13f), 0.4, 0x7AC8FF, null, 10);
        put("spirits", glow(0xE8C878, 0.24f), 0.4, 0xE8C878, null, 14);
        put("fly", new DustParticleOptions(0x2E3A2E, 0.9f), 0.2, 0x5A6A5A, null, 4);
        put("wasp", new DustParticleOptions(0xE8B820, 0.9f), 0.2, 0xE8B820, null, 4);
        put("egg", new DustParticleOptions(0xE8E0C8, 1.4f), 0.2, 0xE8E0C8, null, 12);
        put("rock", new DustParticleOptions(0x6A6A76, 3.0f), 0.35, 0x6A6A76, null, 16);
        put("mend", glow(0x7CFF8C, 0.13f), 0.4, 0x7CFF8C, null, 12);
        put("bitter", glow(0xC8FF4A, 0.13f), 0.4, 0xC8FF4A, glow(0xB03AE0, 0.08f), 12);
        put("grapple", glow(0xD8A860, 0.10f), 0.2, 0xD8A860, null, 8);
        put("lift", glow(0xD8F0FF, 0.12f), 0.5, 0xD8F0FF, null, 8);
        put("cloud", ParticleTypes.LARGE_SMOKE, 0.5, 0x8C9AB8, null, 14);
        put("crate", glow(0xC8843A, 0.22f), 0.5, 0xC8843A, ParticleTypes.SMOKE, 10);
        put("seed", glow(0xFF9CCB, 0.12f), 0.5, 0xFF9CCB, null, 8);
    }

    static BoltLook of(String key) {
        return key.startsWith("note_") ? NOTE : LOOKS.getOrDefault(key, OTHER);
    }

    /** The same in another colour. */
    static ParticleOptions coloured(int rgb) {
        return glow(rgb, 0.14f);
    }

    private static void put(String key, ParticleOptions trail, double spacing, int colour, ParticleOptions accent,
                            int burst) {
        LOOKS.put(key, new BoltLook(trail, spacing, colour, accent, burst));
    }

    private static ParticleOptions glow(int rgb, float size) {
        return ModParticles.glow(rgb, size);
    }
}
