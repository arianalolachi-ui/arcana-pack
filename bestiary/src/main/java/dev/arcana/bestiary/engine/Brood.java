package dev.arcana.bestiary.engine;

/**
 * Enemies that make more enemies: a Brood Bloat falls apart into small bloats when it is nearly dead, and a Gloamwing
 * spits out Duskwings.
 */
public final class Brood {

    /** A Brood Bloat splits when a hit takes it below this. */
    public static final double SPLIT_HEALTH = 8.0;
    /** How many small ones come out. */
    public static final int LITTER = 3;
    /** Noita has no limit. Ours keeps a long fight from filling the cave: no more hatch with this many around. */
    public static final int MOST_DUSKWINGS = 6;

    private Brood() {
    }

    /** Whether the hit that took it from {@code before} to {@code after} splits it. Happens once in its life. */
    public static boolean splits(EnemyType kind, double before, double after) {
        return kind == EnemyType.BROOD_BLOAT && before > SPLIT_HEALTH && after <= SPLIT_HEALTH;
    }

    public static boolean hatches(int duskwingsAround) {
        return duskwingsAround < MOST_DUSKWINGS;
    }
}
