package dev.arcana.bestiary.engine;

import dev.arcana.bestiary.engine.EnemyShot.Velocity;

/**
 * How a worm moves. In the ground it swims: it keeps going and can only bend its way so fast. In the open it has nothing
 * to push against and flies on like a thrown stone, so it leaps out of a floor and falls back into it.
 *
 * @param cruise      blocks a tick while it is after nobody
 * @param hunt        blocks a tick while it is
 * @param turnDeg     how far it can turn in a tick while it is after nobody
 * @param huntTurnDeg how far it can turn while it is
 * @param eats        radius of the tunnel it leaves, in blocks; 0 = it slips through and leaves the ground whole
 * @param spacing     blocks from one part of its body to the next
 */
public record Burrow(double cruise, double hunt, double turnDeg, double huntTurnDeg, double eats, double spacing) {

    /** Parts behind the head, the tail included. */
    public static final int PARTS = 6;
    /** Hardest block a worm gets through, on Minecraft's scale. Rest rooms are far harder: they turn it away. */
    public static final double HARDEST = 6.0;

    /** It feels someone this close, with no need to see them. */
    public static final double FEELS = 16.0;
    private static final double FEELS_AT_MOST = 48.0;

    private static final double GAIN = 0.02;
    private static final double GRAVITY = 0.02;
    private static final double FASTEST_FALL = 0.8;

    /** From how far it feels someone who draws worms so much: 0 like anyone, 1 twice as far, and so on. */
    public static double feels(int appeal) {
        return Math.min(FEELS_AT_MOST, FEELS * (1 + Math.max(0, appeal)));
    }

    /** Whether a block this hard turns it away; less than 0 is what nothing breaks. */
    public static boolean stoppedBy(double hardness) {
        return hardness < 0.0 || hardness > HARDEST;
    }

    /** Its velocity a tick later, when its goal lies {@code dx, dy, dz} from it. */
    public Velocity next(Velocity v, double dx, double dy, double dz, boolean inGround, boolean hunting) {
        if (!inGround) {
            return new Velocity(v.x(), Math.max(-FASTEST_FALL, v.y() - GRAVITY), v.z());
        }
        double top = hunting ? hunt : cruise;
        double speed = v.length();
        double faster = speed < top ? Math.min(top, speed + GAIN) : Math.max(top, speed - GAIN);
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far < 1.0e-6) {
            return speed < 1.0e-6 ? v : scaled(v, faster / speed);
        }
        Velocity want = new Velocity(dx / far, dy / far, dz / far);
        if (speed < 1.0e-6) {
            return scaled(want, faster);
        }
        Velocity now = scaled(v, 1.0 / speed);
        double cos = Math.max(-1.0, Math.min(1.0, now.x() * want.x() + now.y() * want.y() + now.z() * want.z()));
        double off = Math.acos(cos);
        double turn = Math.toRadians(hunting ? huntTurnDeg : turnDeg);
        if (off <= turn) {
            return scaled(want, faster);
        }
        // Square to its way, on the goal's side; straight behind it, any side will do.
        Velocity side = new Velocity(want.x() - now.x() * cos, want.y() - now.y() * cos, want.z() - now.z() * cos);
        if (side.length() < 1.0e-6) {
            side = Math.abs(now.y()) < 0.9 ? new Velocity(-now.z(), 0.0, now.x()) : new Velocity(1.0, 0.0, 0.0);
        }
        side = scaled(side, 1.0 / side.length());
        double along = Math.cos(turn) * faster;
        double across = Math.sin(turn) * faster;
        return new Velocity(now.x() * along + side.x() * across, now.y() * along + side.y() * across,
                now.z() * along + side.z() * across);
    }

    private static Velocity scaled(Velocity v, double by) {
        return new Velocity(v.x() * by, v.y() * by, v.z() * by);
    }
}
