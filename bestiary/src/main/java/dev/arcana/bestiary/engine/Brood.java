package dev.arcana.bestiary.engine;

/**
 * Enemies that make more enemies: a Brood Bloat falls apart into small bloats when it is nearly dead, a Gloamwing
 * spits out Duskwings, and a Warcaller calls Lobbers.
 */
public final class Brood {

    /** A Brood Bloat splits when a hit takes it below this. */
    public static final double SPLIT_HEALTH = 8.0;
    /** How many small ones come out. */
    public static final int LITTER = 3;
    /** Noita has no limit. Ours keeps a long fight from filling the cave: no more hatch with this many around. */
    public static final int MOST_DUSKWINGS = 6;

    /** A Warcaller calls someone each time its health drops past one of this many even steps, full health included. */
    public static final int CALLS = 5;
    /** No more come with this many Lobbers around: a limit of ours too, or a Mender could keep them coming for ever. */
    public static final int MOST_LOBBERS = 6;

    private Brood() {
    }

    /** Whether the hit that took it from {@code before} to {@code after} splits it. Happens once in its life. */
    public static boolean splits(EnemyType kind, double before, double after) {
        return kind == EnemyType.BROOD_BLOAT && before > SPLIT_HEALTH && after <= SPLIT_HEALTH;
    }

    /** How many come to help after the hit that took it from {@code before} to {@code after} of {@code full}. The first scratch calls one. */
    public static int calls(EnemyType kind, double full, double before, double after, int lobbersAround) {
        if (kind != EnemyType.WARCALLER) {
            return 0;
        }
        double step = full / CALLS;
        int n = 0;
        for (int i = 1; i <= CALLS; i++) {
            if (after < i * step && i * step <= before) {
                n++;
            }
        }
        return Math.max(0, Math.min(n, MOST_LOBBERS - lobbersAround));
    }

    public static boolean hatches(int duskwingsAround) {
        return duskwingsAround < MOST_DUSKWINGS;
    }
}
