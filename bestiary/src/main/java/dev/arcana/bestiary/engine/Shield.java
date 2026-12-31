package dev.arcana.bestiary.engine;

/**
 * A guardian's shield, after Noita's: a shell that stops whatever comes in from outside as long as it has some energy left.
 * A shot costs it what the shot is worth, and it recovers all the time. So single heavy shots never get through, and many
 * in a row do; so does everything from within.
 */
public final class Shield {

    /**
     * @param radius   blocks from the middle of the body
     * @param recovers share of its energy it gets back in a second
     */
    public record Shell(double radius, double recovers) {
    }

    /** With less than this it lets everything through. */
    static final double NEEDS = 0.2;
    /** Points of damage that take all of its energy. */
    static final double HOLDS = 17.0;

    private final Shell shell;
    private double energy;

    /** It starts with nothing and is up a moment later. */
    public Shield(Shell shell) {
        this.shell = shell;
    }

    public double radius() {
        return shell.radius;
    }

    public void tick() {
        energy = Math.min(1.0, energy + shell.recovers / 20.0);
    }

    public boolean isUp() {
        return energy >= NEEDS;
    }

    /** Whether it stops a shot of this much damage. Even one that does none costs it a little. */
    public boolean stops(double damage) {
        if (!isUp()) {
            return false;
        }
        energy = Math.max(0.0, energy - Math.max(0.05, damage / HOLDS));
        return true;
    }

    /**
     * Whether something at {@code (x, y, z)}, seen from the middle, gets inside {@code radius} from outside with its next
     * step. What is inside already goes on.
     */
    public static boolean enters(double radius, double x, double y, double z, double vx, double vy, double vz) {
        if (x * x + y * y + z * z <= radius * radius) {
            return false;
        }
        double speed2 = vx * vx + vy * vy + vz * vz;
        double t = speed2 < 1.0e-9 ? 0.0 : Math.clamp(-(x * vx + y * vy + z * vz) / speed2, 0.0, 1.0);
        double nx = x + vx * t;
        double ny = y + vy * t;
        double nz = z + vz * t;
        return nx * nx + ny * ny + nz * nz <= radius * radius;
    }
}
