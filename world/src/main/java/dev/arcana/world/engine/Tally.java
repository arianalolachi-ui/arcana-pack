package dev.arcana.world.engine;

import java.util.Locale;

/**
 * What a run comes to, for the screen at its end. As in Noita: how deep, how long, how many enemies, how much gold.
 *
 * @param ticks  how long somebody in it was alive
 * @param kills  enemies the players killed, together
 * @param lowest the lowest height anyone got to
 * @param gold   what was left when it ended; everybody shares one purse
 */
public record Tally(int ticks, int kills, int lowest, int gold) {

    public static final Tally NONE = new Tally(0, 0, Descent.GROUND, 0);

    private static final int TICKS_PER_SECOND = 20;

    public Tally tick() {
        return new Tally(ticks + 1, kills, lowest, gold);
    }

    public Tally kill() {
        return new Tally(ticks, kills + 1, lowest, gold);
    }

    public Tally at(int y) {
        return y < lowest ? new Tally(ticks, kills, y, gold) : this;
    }

    public Tally withGold(int left) {
        return new Tally(ticks, kills, lowest, left);
    }

    /** Blocks below the start. */
    public int depth() {
        return Descent.GROUND - lowest;
    }

    /** The deepest area anyone got to. */
    public Area area() {
        return Area.at(lowest);
    }

    /** "4:09", or "1:04:09" after an hour. */
    public String time() {
        int seconds = ticks / TICKS_PER_SECOND;
        return seconds < 3600 ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
