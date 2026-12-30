package dev.arcana.bestiary.engine;

/**
 * The Deepwright, who waits at the bottom of a run: how much it stands. The shape is Noita's (docs/DESIGN.md section 9):
 * shots barely scratch it, blows and kicks count double, and whatever the player gathered on the way down to make the end
 * worth more makes it harder too. That is its {@code strength}; 0 is the plain fight.
 */
public final class BossRules {

    /** Blocks around it in which it goes over to a blow at once. */
    public static final double CLOSE = 4.0;
    /** Further than this it stops its attacks and comes after them. */
    public static final double FAR = 44.0;
    /** Further than this they have left its hall. It digs itself out, and never goes back. */
    public static final double GONE = 81.0;
    /** Radius of its shield, from its middle. */
    public static final double SHIELD = 3.2;
    /** How many shots the shield of a plain fight stops before it bursts. */
    public static final int SHIELD_SHOTS = 12;
    /** Radius of the tunnel it digs. */
    public static final double DIGS = 4.0;
    /** Radius in which it does away with burning and poisonous liquids. */
    public static final int CLEANSES = 16;

    private BossRules() {
    }

    /** Half as much again with the first bit of strength, and at ten of it some fifty times. */
    public static double health(int strength) {
        int s = Math.max(0, strength);
        return Math.round((1150 + 60 * Math.pow(2, s) + 380 * s) / 10.0) * 10;
    }

    /** At this health it loses its shutters and its temper: a tenth of all, within bounds. */
    public static double ragesAt(double fullHealth) {
        return Math.max(225, Math.min(1000, fullHealth * 0.1));
    }

    public static Resistances resistances(int strength) {
        boolean hard = strength >= 3;
        return Resistances.BASE
                .with(DamageType.MELEE, strength >= 11 ? 0.5 : strength >= 5 ? 1.0 : hard ? 1.5 : 2.0)
                .with(DamageType.PROJECTILE, hard ? 0.2 : 0.3)
                .with(DamageType.EXPLOSION, 0.2)
                .with(DamageType.FIRE, hard ? 0.0 : 0.1);
    }

    /** Whether its shield gives way at all. */
    public static boolean shieldBursts(int strength) {
        return strength <= 0;
    }

    /**
     * Whether something at {@code (x, y, z)}, seen from the middle of the shield, gets in from outside with its next step.
     * What is inside already goes on.
     */
    public static boolean entersShield(double x, double y, double z, double vx, double vy, double vz) {
        if (x * x + y * y + z * z <= SHIELD * SHIELD) {
            return false;
        }
        double speed2 = vx * vx + vy * vy + vz * vz;
        double t = speed2 < 1.0e-9 ? 0.0 : Math.clamp(-(x * vx + y * vy + z * vz) / speed2, 0.0, 1.0);
        double nx = x + vx * t;
        double ny = y + vy * t;
        double nz = z + vz * t;
        return nx * nx + ny * ny + nz * nz <= SHIELD * SHIELD;
    }

    /** The most helpers it has around it. */
    public static int helpers(int strength) {
        return 3 + Math.max(0, strength);
    }
}
