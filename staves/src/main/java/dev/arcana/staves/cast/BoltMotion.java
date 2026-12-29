package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Mods;
import net.minecraft.world.phys.Vec3;

/** The parts of a bolt's flight that the server (Bolt) and the aim preview on the client must agree on. */
public final class BoltMotion {

    /** Fastest a bolt may go, in blocks per tick. */
    static final double MAX_SPEED = 3.5;
    /** Share of its speed a returning bolt keeps each tick, so that the pull can turn it round. */
    private static final double RETURN_DRAG = 0.94;

    private BoltMotion() {
    }

    /** Speed at launch, in blocks per tick. */
    public static double speed(BoltParams p, Mods m) {
        return Math.min(MAX_SPEED, p.speed() * m.speedMult());
    }

    public static int lifetime(BoltParams p, Mods m) {
        return Math.max(1, (int) Math.round(p.lifetimeTicks() * m.lifetimeMult()) + m.lifetimeAdd());
    }

    /**
     * One tick of a returning bolt: it slows a little and is pulled toward its caster, so it flies out, turns and
     * comes back.
     *
     * @param pull {@link Mods#returning}
     */
    public static Vec3 pullBack(Vec3 vel, Vec3 pos, Vec3 casterCentre, double pull) {
        Vec3 back = casterCentre.subtract(pos);
        double dist = back.length();
        Vec3 v = vel.scale(RETURN_DRAG);
        if (dist > 1.0e-3) {
            v = v.add(back.scale(pull / dist));
        }
        double speed = v.length();
        return speed > MAX_SPEED ? v.scale(MAX_SPEED / speed) : v;
    }
}
