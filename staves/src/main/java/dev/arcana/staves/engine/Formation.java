package dev.arcana.staves.engine;

/** The shapes a shot's projectiles can leave in: each flies off at its own angle from the aim. */
public final class Formation {

    private Formation() {
    }

    /**
     * Degrees between the aim and the {@code index}th of {@code count} projectiles. A pattern below 180 fans them out
     * evenly from one side to the other, so with an uneven number the middle one goes straight; 180 or more spaces them
     * all the way round, the first one straight.
     *
     * @param patternDeg {@link Mods#patternDeg}
     */
    public static double angle(double patternDeg, int index, int count) {
        if (patternDeg <= 0 || count < 2) {
            return 0.0;
        }
        if (patternDeg >= 180) {
            return 360.0 * index / count;
        }
        return -patternDeg + 2.0 * patternDeg * index / (count - 1);
    }
}
