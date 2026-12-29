package dev.arcana.perks.engine;

/** The perks about enemies themselves, in numbers. Damage is in the pack's points, lengths in blocks. */
public final class FoeRules {

    /** Bold Strikes: an enemy this near counts as close. */
    public static final double BOLD_RADIUS = 5.6;

    /** Barbed Aura: how far it reaches past your body, and how often it stings. */
    public static final double BARBS_REACH = 1.6;
    public static final int BARBS_TICKS = 10;
    private static final double BARBS_LEAST = 8.0;
    private static final double BARBS_MOST = 30.0;

    public static final double BURST_RADIUS = 2.8;
    public static final double BURST_DAMAGE = 35.0;

    /** Restless Dead: how near you an enemy has to die, how long its ghost stays and how often it hurts. */
    public static final double GHOST_RANGE = 16.0;
    public static final int GHOST_LIFE = 600;
    public static final int GHOST_TICKS = 10;
    public static final double GHOST_REACH = 0.8;
    public static final int MOST_GHOSTS = 30;
    private static final double GHOST_DAMAGE = 6.0;

    /** Lashing Grudge: its reach, and the ticks between two lashes. */
    public static final double LASH_RANGE = 12.0;
    public static final int LASH_WAIT = 6;
    private static final double LASH_DAMAGE = 14.0;

    /** Unseen: how long enemies see you after you gave yourself away. */
    public static final int SEEN_TICKS = 60;

    private FoeRules() {
    }

    /** What a sting of Barbed Aura does: the worse you are off, the more. */
    public static double barbs(double health, double max) {
        double left = Math.clamp(max <= 0.0 ? 1.0 : health / max, 0.0, 1.0);
        return BARBS_MOST - (BARBS_MOST - BARBS_LEAST) * left;
    }

    public static double ghostDamage(int copies) {
        return GHOST_DAMAGE * copies;
    }

    public static double lash(int copies) {
        return LASH_DAMAGE * copies;
    }

    /** How many times its damage a shot does that Return to Sender sends back. */
    public static double returned(int copies) {
        return 2.0 * copies;
    }

    /** How the herds feel about each other ({@code Herd.attacks}): below 0 they fight more. */
    public static int mood(int discord, int love) {
        return love - discord;
    }
}
