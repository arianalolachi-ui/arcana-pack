package dev.arcana.bestiary.engine;

/**
 * The player's side of the health rules, after Noita's: 100 points, no fall damage, nothing heals by itself, and
 * explosions hurt far less than they hurt enemies.
 */
public final class PlayerRules {

    public static final double MAX_HEALTH = 100.0;

    /** Vanilla players have 20 points, so vanilla damage and healing to a player count this many times over. */
    public static final double VANILLA_SCALE = MAX_HEALTH / 20.0;

    public static final boolean NATURAL_REGENERATION = false;

    public static final Resistances RESISTANCES = Resistances.BASE.with(DamageType.EXPLOSION, 0.4);

    private PlayerRules() {
    }

    /** Vanilla damage or healing (half-hearts) in our points. */
    public static double fromVanilla(double halfHearts) {
        return halfHearts * VANILLA_SCALE;
    }

    /** Our points in vanilla half-hearts. */
    public static double toVanilla(double points) {
        return points / VANILLA_SCALE;
    }
}
