package dev.arcana.staves.engine;

/**
 * How long a bolt lasts. As in Noita, modifiers can take off more than there is: a lifetime of exactly -1 never runs out,
 * and anything else below 1 is over at once.
 */
public final class Lifetime {

    /** Never runs out. */
    public static final int ENDLESS = -1;
    /** Frames by which a flying bolt's lifetime differs from cast to cast, either way, as most do in Noita. */
    public static final int VARIES = 7;
    /** Noita's frames in one of our ticks. Counted in ticks, luck would hit exactly -1 three times as often. */
    private static final int FRAMES = 3;

    private Lifetime() {
    }

    /**
     * @param luck from -{@link #VARIES} to {@link #VARIES}. It only counts where it can matter, for a flying bolt that
     *             modifiers have cut short.
     * @return ticks, at least 1, or {@link #ENDLESS}
     */
    public static int of(BoltParams p, Mods m, int luck) {
        int life = (int) Math.round(p.lifetimeTicks() * m.lifetimeMult()) + m.lifetimeAdd();
        if (p.effect() == BoltParams.Effect.VANISH) {
            return life < 1 ? ENDLESS : life; // whoever is away for no time at all doesn't come back
        }
        Flight f = p.flight();
        if (life < p.lifetimeTicks() && !f.ghost() && !f.rests() && !f.instant() && p.area() == Area.NONE) {
            int frames = life * FRAMES + luck;
            return frames == ENDLESS * FRAMES ? ENDLESS : Math.max(1, Math.round((float) frames / FRAMES));
        }
        return life == ENDLESS && !f.instant() ? ENDLESS : Math.max(1, life);
    }
}
