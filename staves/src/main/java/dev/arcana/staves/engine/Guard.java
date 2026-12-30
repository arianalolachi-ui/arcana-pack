package dev.arcana.staves.engine;

import java.util.Arrays;

/**
 * What stops shots: one ball ({@link Area.Kind#SHIELD}) or several that circle its caster ({@link Area.Kind#RING}). A
 * shot that comes in from outside is stopped and costs its damage in energy; one fired inside goes out freely. Pure
 * rules; {@code cast/Bolt} finds the shots.
 */
public final class Guard {

    /** Of each ball in a ring. */
    public static final double PART_RADIUS = 0.9;
    private static final double PART_ENERGY = 20.0;
    private static final double PART_RECHARGE = 0.3;
    /** Radians a tick. */
    private static final double TURN = 0.25;
    /** With less than this left it lets everything through. */
    private static final double LEAST = 2.0;

    private final double distance;
    private final double radius;
    private final double most;
    private final double recharge;
    private final double[] energy;
    private double angle;

    private Guard(int parts, double distance, double radius, double most, double recharge) {
        this.distance = distance;
        this.radius = radius;
        this.most = most;
        this.recharge = recharge;
        this.energy = new double[parts];
        Arrays.fill(energy, most);
    }

    /** For a SHIELD its power is its energy, for a RING how many balls there are; null for any other area. */
    public static Guard of(Area area) {
        return switch (area.kind()) {
            case SHIELD -> new Guard(1, 0.0, area.radius(), area.power(), 0.0);
            case RING -> new Guard((int) area.power(), area.radius(), PART_RADIUS, PART_ENERGY, PART_RECHARGE);
            default -> null;
        };
    }

    public void tick() {
        angle += TURN;
        for (int i = 0; i < energy.length; i++) {
            energy[i] = Math.min(most, energy[i] + recharge);
        }
    }

    public int parts() {
        return energy.length;
    }

    public double radius() {
        return radius;
    }

    public boolean up(int part) {
        return energy[part] >= LEAST;
    }

    /** Where a ball is, seen from the middle; they are all level with it. */
    public double x(int part) {
        return Math.cos(angle + 2 * Math.PI * part / energy.length) * distance;
    }

    public double z(int part) {
        return Math.sin(angle + 2 * Math.PI * part / energy.length) * distance;
    }

    /** Used up, and not coming back. */
    public boolean spent() {
        if (recharge > 0) {
            return false;
        }
        for (int i = 0; i < energy.length; i++) {
            if (up(i)) {
                return false;
            }
        }
        return true;
    }

    /** Whether it stops a shot at (x, y, z), seen from the middle, that is about to move by (vx, vy, vz). Uses energy. */
    public boolean stops(double x, double y, double z, double vx, double vy, double vz, double damage) {
        for (int i = 0; i < energy.length; i++) {
            if (up(i) && enters(x - x(i), y, z - z(i), vx, vy, vz)) {
                energy[i] -= Math.max(damage, 0.0);
                return true;
            }
        }
        return false;
    }

    private boolean enters(double x, double y, double z, double vx, double vy, double vz) {
        double r2 = radius * radius;
        double speed2 = vx * vx + vy * vy + vz * vz;
        if (x * x + y * y + z * z <= r2 || speed2 < 1.0e-9) {
            return false;
        }
        double t = Math.clamp(-(x * vx + y * vy + z * vz) / speed2, 0.0, 1.0);
        double cx = x + vx * t;
        double cy = y + vy * t;
        double cz = z + vz * t;
        return cx * cx + cy * cy + cz * cz <= r2;
    }
}
