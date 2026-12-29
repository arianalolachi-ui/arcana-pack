package dev.arcana.perks.engine;

/** What perks do to gold, in numbers. The kinds are Noita's, the numbers mostly ours (docs/PERKS.md). */
public final class GoldTuning {

    private static final double LURE_RANGE = 7.0;
    private static final double LURE_RANGE_PER_COPY = 2.5;
    private static final double BURST_RADIUS = 1.8;
    private static final double BURST_RADIUS_PER_COPY = 0.4;
    private static final double BURST_RADIUS_MAX_BONUS = 1.5;
    private static final double BURST_DAMAGE = 20.0;
    private static final double BURST_DAMAGE_PER_COPY = 10.0;

    private GoldTuning() {
    }

    /** What a nugget is worth to someone with this many Golden Touches: every copy doubles it. */
    public static int touched(int amount, int copies) {
        return (int) Math.min(Integer.MAX_VALUE, (long) amount << Math.min(copies, 31));
    }

    /** What a trick kill pays, given what it pays without perks: every Sly Profit doubles it. */
    public static int trickFactor(int plain, int copies) {
        return plain << Math.min(copies, 10);
    }

    /** How far Gold Lure reaches, in blocks. */
    public static double lureRange(int copies) {
        return LURE_RANGE + LURE_RANGE_PER_COPY * (copies - 1);
    }

    /** How wide a nugget of Volatile Gold bursts, in blocks. Big ones burst a little wider. */
    public static double burstRadius(int amount, int copies) {
        return BURST_RADIUS + BURST_RADIUS_PER_COPY * (copies - 1) + bonus(amount);
    }

    public static double burstDamage(int amount, int copies) {
        return (BURST_DAMAGE + BURST_DAMAGE_PER_COPY * (copies - 1)) * (1.0 + bonus(amount));
    }

    /** 0 for the smallest nugget, rising ever more slowly to {@link #BURST_RADIUS_MAX_BONUS}. */
    private static double bonus(int amount) {
        double extra = Math.max(0, amount - 10);
        return BURST_RADIUS_MAX_BONUS * extra / (extra + 500.0);
    }
}
