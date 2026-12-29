package dev.arcana.world.engine;

/** Smooth 3D value noise, -1 to 1. */
final class Noise {

    private Noise() {
    }

    static double at(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double fx = smooth(x - x0);
        double fy = smooth(y - y0);
        double fz = smooth(z - z0);
        double low = lerp(fz,
                lerp(fx, corner(seed, x0, y0, z0), corner(seed, x0 + 1, y0, z0)),
                lerp(fx, corner(seed, x0, y0, z0 + 1), corner(seed, x0 + 1, y0, z0 + 1)));
        double high = lerp(fz,
                lerp(fx, corner(seed, x0, y0 + 1, z0), corner(seed, x0 + 1, y0 + 1, z0)),
                lerp(fx, corner(seed, x0, y0 + 1, z0 + 1), corner(seed, x0 + 1, y0 + 1, z0 + 1)));
        return lerp(fy, low, high);
    }

    private static double corner(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        return ((h ^ (h >>> 32)) >> 11) * 0x1.0p-52;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }
}
