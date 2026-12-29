package dev.arcana.world.engine;

/** Small seeded random numbers (SplitMix64): the same seed gives the same run on every PC and Java version. */
public final class Rand {

    private long state;

    public Rand(long seed) {
        state = seed;
    }

    /** Mixes numbers into one seed, so that every layer, room or block gets a stream of its own. */
    public static long mix(long seed, long... parts) {
        long h = scramble(seed + 0x9E3779B97F4A7C15L);
        for (long p : parts) {
            h = scramble(h ^ (p * 0xD6E8FEB86659FD93L + 0x9E3779B97F4A7C15L));
        }
        return h;
    }

    private static long scramble(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public long nextLong() {
        state += 0x9E3779B97F4A7C15L;
        return scramble(state);
    }

    /** 0 (included) to 1 (not included). */
    public double next() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }

    public double between(double low, double high) {
        return low + next() * (high - low);
    }

    /** 0 to n - 1. */
    public int below(int n) {
        return (int) (next() * n);
    }

    public boolean chance(double p) {
        return next() < p;
    }
}
