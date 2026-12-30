package dev.arcana.bestiary.engine;

/**
 * How much health an enemy has in each layer of the descent. Noita has no formula for this: nothing grows by itself with
 * depth, but some biomes have their own, tougher version of an enemy, and the first one a feeble version of those it shares
 * with the second. An enemy without a version for a layer has that of the nearest layer above.
 */
public final class Depth {

    /** The layers of a run, from the top: 0 to this minus one. */
    public static final int LAYERS = 7;

    private Depth() {
    }

    /** Points of health in this layer; anything above the first counts as the first, and below the last as the last. */
    public static double health(EnemyType kind, int layer) {
        double[] steps = steps(kind);
        double health = kind.stats().maxHealth();
        for (int i = 0; i < steps.length; i += 2) {
            if (layer >= steps[i]) {
                health = steps[i + 1];
            }
        }
        return health;
    }

    /** From which layer on it has how much health, in pairs. Before the first of them it has what its stats say. */
    private static double[] steps(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> new double[] {1, 12};
            case SAPPER -> new double[] {1, 25};
            case SCATTERGUNNER -> new double[] {1, 22};
            case BLIGHT_BLOAT -> new double[] {1, 19};
            case CAUSTIC_BLOAT -> new double[] {1, 25, 5, 100, 6, 150};
            case BROOD_BLOAT -> new double[] {1, 125};
            case CINDER_ADEPT -> new double[] {1, 125, 5, 375};
            case STORM_ADEPT -> new double[] {5, 375, 6, 425};
            case LONGSHOT -> new double[] {4, 90, 5, 155};
            // Tougher in the jungle and nowhere else.
            case RATTLER, LOBBER -> new double[] {4, 50, 5, 25};
            case MENDER -> new double[] {4, 50, 5, 18};
            case WARCALLER -> new double[] {4, 200, 5, 300};
            case TREADHULK -> new double[] {5, 337};
            case TORCHFRAME -> new double[] {5, 150};
            case DELVEWORM -> new double[] {6, 3000};
            default -> new double[0];
        };
    }
}
