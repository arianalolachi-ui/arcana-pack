package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Mods;
import net.minecraft.world.phys.Vec3;

/** The parts of a bolt's flight that the server (Bolt) and the aim preview on the client must agree on. */
public final class BoltMotion {

    /** Fastest a bolt may go, in blocks per tick. */
    static final double MAX_SPEED = 3.5;
    /** Widest a damage multiplier can make a blast, in blocks: the blocks it checks grow with the cube of this. */
    private static final double MAX_BLAST = 7.0;
    /** Share of its speed a returning bolt keeps each tick, so that the pull can turn it round. */
    private static final double RETURN_DRAG = 0.94;
    /** Speed a bolt keeps when it bounces. */
    private static final double BOUNCE_KEEP = 0.85;

    private BoltMotion() {
    }

    /** Speed at launch, in blocks per tick. */
    public static double speed(BoltParams p, Mods m) {
        return Math.min(MAX_SPEED, p.speed() * m.speedMult());
    }

    public static int lifetime(BoltParams p, Mods m) {
        return Math.max(1, (int) Math.round(p.lifetimeTicks() * m.lifetimeMult()) + m.lifetimeAdd());
    }

    /** One tick of ordinary flight: it falls, and slows down or speeds up. */
    public static Vec3 advance(Vec3 vel, BoltParams p, Mods m) {
        Vec3 v = vel.add(0.0, -p.gravity(), 0.0);
        double accel = p.flight().accel() * m.accel();
        if (accel != 1.0) {
            v = v.scale(accel);
        }
        double speed = v.length();
        return accel > 1.0 && speed > MAX_SPEED ? v.scale(MAX_SPEED / speed) : v;
    }

    public static int bounces(BoltParams p, Mods m) {
        return p.bounces() + m.bounces();
    }

    /** Off a surface that faces {@code normal}. */
    public static Vec3 bounce(Vec3 vel, Vec3 normal) {
        return vel.subtract(normal.scale(2.0 * vel.dot(normal))).scale(BOUNCE_KEEP);
    }

    /**
     * Blast radius in blocks (0 = no blast). A damage multiplier also widens it, by its cube root: five times the
     * damage makes the crater about 1.7 times as wide, never past {@link #MAX_BLAST}.
     */
    static double blastRadius(BoltParams p, Mods m) {
        double radius = p.explosion() + m.explosionAdd();
        return m.damageMult() <= 1.0 ? radius : Math.max(radius, Math.min(MAX_BLAST, radius * Math.cbrt(m.damageMult())));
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
