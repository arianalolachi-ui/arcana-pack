package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Lifetime;
import dev.arcana.staves.engine.Mods;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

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

    /** Ticks, or {@link Lifetime#ENDLESS}. */
    static int lifetime(BoltParams p, Mods m) {
        return Lifetime.of(p, m, ThreadLocalRandom.current().nextInt(-Lifetime.VARIES, Lifetime.VARIES + 1));
    }

    /** For the aim preview: without luck, and as far as anyone can see for one that never ends. */
    public static int expectedLifetime(BoltParams p, Mods m) {
        int life = Lifetime.of(p, m, 0);
        return life == Lifetime.ENDLESS ? 200 : life;
    }

    /** One tick of ordinary flight: it falls, and slows down or speeds up. */
    public static Vec3 advance(Vec3 vel, BoltParams p, Mods m) {
        return accelerate(vel.add(0.0, -gravity(p, m), 0.0), p.flight().accel() * m.accel());
    }

    /** A bolt that passes through blocks loses speed in them, but never gets stuck. */
    public static Vec3 inBlocks(Vec3 vel) {
        double speed = vel.length();
        return speed < 1.0e-6 ? vel : vel.scale(Math.max(Math.min(speed, 0.2), speed * 0.7) / speed);
    }

    public static int bounces(BoltParams p, Mods m) {
        return (m.noOwnBounces() ? 0 : p.bounces()) + m.bounces();
    }

    /** Off a surface that faces {@code normal}. */
    public static Vec3 bounce(Vec3 vel, Vec3 normal) {
        return vel.subtract(normal.scale(2.0 * vel.dot(normal))).scale(BOUNCE_KEEP);
    }

    /** A thing with weight ({@code Flight.rests}) hits a surface: a dull bounce and a slide; zero once it lies still. */
    public static Vec3 tumble(Vec3 vel, Vec3 normal) {
        Vec3 into = normal.scale(vel.dot(normal));
        Vec3 v = vel.subtract(into).scale(0.7).subtract(into.scale(0.4));
        return normal.y > 0.5 && v.length() < 0.15 ? Vec3.ZERO : v;
    }

    /** Blast radius before anything that multiplies it. */
    static double plainBlast(BoltParams p, Mods m) {
        return Math.max(0.0, p.explosion() + m.explosionAdd());
    }

    /** Downward pull in blocks per tick, every tick. */
    public static double gravity(BoltParams p, Mods m) {
        return p.gravity() + m.gravityAdd();
    }

    /**
     * Blast radius in blocks (0 = no blast). A damage multiplier also widens it, by its cube root: five times the
     * damage makes the crater about 1.7 times as wide, never past {@link #MAX_BLAST}.
     */
    static double blastRadius(BoltParams p, Mods m) {
        double radius = plainBlast(p, m) * m.blastScale();
        return m.damageMult() <= 1.0 ? radius : Math.max(radius, Math.min(MAX_BLAST, radius * Math.cbrt(m.damageMult())));
    }

    /** One tick of a bolt that speeds up or slows down ({@link Mods#accel}). */
    public static Vec3 accelerate(Vec3 vel, double accel) {
        if (accel == 1.0) {
            return vel;
        }
        Vec3 v = vel.scale(accel);
        double speed = v.length();
        return speed > MAX_SPEED ? v.scale(MAX_SPEED / speed) : v;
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
