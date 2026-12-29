package dev.arcana.world.engine;

/** What hearts add to a player's maximum health (100 at the start). The proportions are Noita's, the numbers ours. */
public final class HeartRules {

    /** The heart of a rest room; it also heals to full. */
    public static final int REST = 8;
    /** A heart found in the caves; it doesn't heal. */
    public static final int FOUND = 20;
    private static final double MOST = 4.0;

    private HeartRules() {
    }

    /** What a found heart adds. The first copy of the perk doubles it, further ones do less, up to four times as much. */
    public static double found(int perkCopies) {
        return FOUND * (perkCopies == 0 ? 1.0 : Math.min(MOST, 2.0 + 0.25 * (perkCopies - 1)));
    }
}
