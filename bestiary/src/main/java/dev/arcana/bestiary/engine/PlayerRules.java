package dev.arcana.bestiary.engine;

/**
 * The player's side of the health rules, after Noita's: 100 points, no fall damage, nothing heals by itself, and
 * explosions hurt far less than they hurt enemies.
 */
public final class PlayerRules {

    public static final double MAX_HEALTH = 100.0;

    /** Vanilla players have 20 points, so vanilla damage and healing to a player count this many times over. */
    public static final double VANILLA_SCALE = MAX_HEALTH / 20.0;

    /** At this much or less the health bar warns. The same points for everyone, however high their maximum is. */
    public static final double LOW_HEALTH = 33.0;

    /**
     * How long burning goes on after leaving the flames, as a share of Minecraft's 8 seconds: 2 seconds, about as long
     * as in Noita. Burning takes 5 points a second, so 8 of them would take 40.
     */
    public static final double BURNING_TIME = 0.25;

    public static final Resistances RESISTANCES = Resistances.BASE.with(DamageType.EXPLOSION, 0.4);

    private PlayerRules() {
    }

    /** Vanilla damage or healing (half-hearts) in our points. */
    public static double fromVanilla(double halfHearts) {
        return halfHearts * VANILLA_SCALE;
    }

    /**
     * What a hit takes from a player.
     *
     * @param vanillaScale the amount is in Minecraft's half-hearts, not in our points
     */
    public static double damageTaken(DamageType type, double amount, boolean vanillaScale) {
        return (vanillaScale ? fromVanilla(amount) : amount) * RESISTANCES.factor(type);
    }
}
