package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Path;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Bends one bolt's flight as its {@link Path}s say. The server's bolts and the aim preview both use it, once per tick
 * before the bolt moves. All numbers are ours. Noita's shapes lie in its 2D plane; turns to the side are level here.
 *
 * <p>Bounded: a foe is looked for every other tick, and nearby blocks with six short rays every other tick.
 */
public final class BoltPath {

    private static final double WEAVE_SWING = Math.toRadians(42);
    private static final double WEAVE_STEP = Math.PI * 2 / 8;    // a full swing every 8 ticks
    private static final double JITTER = 0.35;
    private static final double PING_PONG_KEEP = 0.85;
    private static final double PING_PONG_LEG = 7.0;             // blocks between two turns, about
    private static final double CIRCLE_TURN = 0.45;              // radians a tick
    private static final double SPIRAL_ANGLE = Math.toRadians(68);
    private static final double WALL_RANGE = 2.5;
    private static final double HOVER_RANGE = 4.0;
    private static final double HOVER_HEIGHT = 1.4;
    private static final int TURN_AGE = 7;                       // when DROP and CLIMB turn
    private static final double CLOSE_RANGE = 4.5;
    private static final double SEEK_RANGE = 12.0;
    private static final double PULL_KEEP = 0.65;                // of its speed, each tick
    private static final double PULL = 0.6;                      // so it ends up at 1.7 blocks a tick, whatever it was
    private static final double AIM_RANGE = 16.0;
    private static final double AIM_SHARE = 0.95;
    private static final double AIM_SCATTER = 0.03;
    private static final int BLINK_EVERY = 4;
    private static final double BLINK_LENGTH = 2.2;
    private static final double ORBIT_TURN = 0.4;                // radians a tick

    private static final double STAFF_RANGE = 48.0;
    /** What counts as a staff that lies about. Mods that let staffs lie about in their own way add theirs. */
    public static final List<Predicate<Entity>> STAFFS = new ArrayList<>(List.of(
            e -> e instanceof ItemEntity item && item.getItem().getItem() instanceof StaffItem));

    private final Set<Path> paths;
    private final Vec3 start;
    private final Predicate<Entity> foes;
    private double weave;
    private int untilTurn = 4;
    private double orbitRadius;
    private double orbitAngle;
    private Entity foe;

    /** @param foes what homing may turn to; null for the aim preview, which also leaves out anything random */
    public BoltPath(Set<Path> paths, Vec3 start, Predicate<Entity> foes) {
        this.paths = paths;
        this.start = start;
        this.foes = foes;
    }

    /** Whether the bolt flies through blocks. */
    public boolean throughBlocks() {
        return paths.contains(Path.ORBIT);
    }

    /** Where the bolt is before it moves in this tick: a blinking bolt has skipped ahead. */
    public Vec3 skip(Vec3 pos, Vec3 vel, int age) {
        return paths.contains(Path.BLINK) && age % BLINK_EVERY == 0 && vel.lengthSqr() > 1.0e-8
                ? pos.add(vel.normalize().scale(BLINK_LENGTH)) : pos;
    }

    /**
     * The bolt's velocity for this tick.
     *
     * @param age ticks since it was cast, 1 in the first
     */
    public Vec3 bend(Level level, Entity caster, Vec3 pos, Vec3 vel, int age) {
        Vec3 v = vel;
        for (Path path : paths) {
            v = bend(path, level, caster, pos, v, age);
        }
        double speed = v.length();
        // An orbit's first step leads from the staff to its circle, which can be further than a bolt may fly.
        return paths.isEmpty() || paths.contains(Path.ORBIT) || speed <= BoltMotion.MAX_SPEED ? v
                : v.scale(BoltMotion.MAX_SPEED / speed);
    }

    private Vec3 bend(Path path, Level level, Entity caster, Vec3 pos, Vec3 v, int age) {
        double speed = v.length();
        return switch (path) {
            case WEAVE -> {
                double to = WEAVE_SWING * Math.cos(WEAVE_STEP * age);
                double turn = to - weave;
                weave = to;
                yield turned(v, turn);
            }
            case JITTER -> {
                if (foes == null) {
                    yield v;
                }
                ThreadLocalRandom r = ThreadLocalRandom.current();
                yield withSpeed(v.add(r.nextGaussian() * JITTER * speed, r.nextGaussian() * JITTER * speed,
                        r.nextGaussian() * JITTER * speed), speed);
            }
            case PING_PONG -> {
                if (--untilTurn > 0) {
                    yield v;
                }
                untilTurn = (int) Math.clamp(Math.round(PING_PONG_LEG / Math.max(0.1, speed)), 2, 17);
                yield v.scale(-PING_PONG_KEEP).add(0.0, speed * 0.1, 0.0);
            }
            case CIRCLE -> turned(v, CIRCLE_TURN);
            case SPIRAL -> {
                Vec3 out = pos.subtract(start).multiply(1.0, 0.0, 1.0);
                double level2d = Math.sqrt(v.x * v.x + v.z * v.z);
                Vec3 flat = out.lengthSqr() < 1.0e-4 ? new Vec3(v.x, 0.0, v.z) : withSpeed(out, level2d);
                yield turned(flat, SPIRAL_ANGLE).add(0.0, v.y, 0.0);
            }
            case AVOID_WALLS -> age % 2 == 0 ? withSpeed(v.add(awayFromBlocks(level, caster, pos).scale(speed)), speed) : v;
            case HOVER -> {
                Vec3 ground = hit(level, caster, pos, pos.add(0.0, -HOVER_RANGE, 0.0));
                if (ground == null) {
                    yield v;
                }
                double want = Math.clamp((ground.y + HOVER_HEIGHT - pos.y) * 0.5, -0.6, 0.6);
                yield new Vec3(v.x * 0.98, (want + v.y) / 2, v.z * 0.98);
            }
            case DROP -> age == TURN_AGE ? new Vec3(0.0, -2.0 * speed, 0.0) : v;
            case CLIMB -> age == TURN_AGE ? new Vec3(0.0, 2.0 * speed, 0.0) : v;
            case AIM_AT_FOE -> {
                if (age != 1) {
                    yield v;
                }
                Entity target = nearestFoe(level, caster, pos, AIM_RANGE, true);
                if (target == null) {
                    yield v;
                }
                ThreadLocalRandom r = ThreadLocalRandom.current();
                Vec3 dir = v.normalize().scale(1.0 - AIM_SHARE).add(way(pos, target).scale(AIM_SHARE));
                yield turned(withSpeed(dir, speed), r.nextDouble(-AIM_SCATTER, AIM_SCATTER));
            }
            case FLEE_FOES -> toFoe(level, caster, pos, v, age, SEEK_RANGE, -0.3);
            case SEEK_CLOSE -> toFoe(level, caster, pos, v, age, CLOSE_RANGE, 0.6);
            case SEEK_HARDER -> toFoe(level, caster, pos, v.scale(Math.min(1.08, 0.9 + 0.01 * age)), age, SEEK_RANGE,
                    Math.min(0.8, 0.03 * age));
            case PULLED -> {
                look(level, caster, pos, age, SEEK_RANGE);
                yield foe == null ? v : v.scale(PULL_KEEP).add(way(pos, foe).scale(PULL));
            }
            case SEEK_STAFF -> {
                Entity staff = age % 2 == 0 ? looseStaff(level, pos) : null;
                yield staff == null ? v : toward(v, way(pos, staff), 0.5);
            }
            case FOLLOW_AIM -> toward(v, caster.getLookAngle(), 0.35);
            case LEVEL -> new Vec3(v.x, 0.0, v.z);
            case EIGHTHS -> eighths(v);
            case BLINK -> v;
            case ORBIT -> {
                Vec3 centre = caster.getBoundingBox().getCenter();
                if (orbitRadius == 0.0) {
                    orbitRadius = Math.clamp(speed * 2.0, 2.0, 5.0);
                    orbitAngle = Math.atan2(v.z, v.x);
                }
                orbitAngle += ORBIT_TURN;
                yield centre.add(Math.cos(orbitAngle) * orbitRadius, 0.0, Math.sin(orbitAngle) * orbitRadius)
                        .subtract(pos);
            }
        };
    }

    /** Turned to the side by this many radians, keeping its climb. */
    private static Vec3 turned(Vec3 v, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    private static Vec3 withSpeed(Vec3 v, double speed) {
        return v.normalize().scale(speed);
    }

    /** {@code share} of the way from the bolt's direction to another one (negative: away from it), at its own speed. */
    private static Vec3 toward(Vec3 v, Vec3 dir, double share) {
        double speed = v.length();
        Vec3 now = v.normalize();
        Vec3 next = share < 0 ? now.add(dir.scale(share)) : now.scale(1.0 - share).add(dir.scale(share));
        return next.lengthSqr() < 1.0e-6 ? v : withSpeed(next, speed);
    }

    private static Vec3 way(Vec3 pos, Entity to) {
        return to.getBoundingBox().getCenter().subtract(pos).normalize();
    }

    private Vec3 toFoe(Level level, Entity caster, Vec3 pos, Vec3 v, int age, double range, double share) {
        look(level, caster, pos, age, range);
        return foe == null ? v : toward(v, way(pos, foe), share);
    }

    private void look(Level level, Entity caster, Vec3 pos, int age, double range) {
        if (age % 2 == 1 || foe != null && !foe.isAlive()) {
            foe = nearestFoe(level, caster, pos, range, false);
        }
    }

    private Entity looseStaff(Level level, Vec3 pos) {
        return foes == null ? null : level.getEntities((Entity) null, new AABB(pos, pos).inflate(STAFF_RANGE),
                e -> STAFFS.stream().anyMatch(s -> s.test(e))).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(pos))).orElse(null);
    }

    private Entity nearestFoe(Level level, Entity caster, Vec3 pos, double range, boolean inSight) {
        if (foes == null) {
            return null;
        }
        Entity best = null;
        double bestDist = range * range;
        for (Entity e : level.getEntities(caster, new AABB(pos, pos).inflate(range), foes)) {
            Vec3 centre = e.getBoundingBox().getCenter();
            double dist = centre.distanceToSqr(pos);
            if (dist < bestDist && (!inSight || hit(level, caster, pos, centre) == null)) {
                bestDist = dist;
                best = e;
            }
        }
        return best;
    }

    /** A push away from the blocks around, stronger the closer they are. */
    private static Vec3 awayFromBlocks(Level level, Entity caster, Vec3 pos) {
        Vec3 push = Vec3.ZERO;
        for (int i = 0; i < 6; i++) {
            double sign = i % 2 == 0 ? 1.0 : -1.0;
            Vec3 dir = new Vec3(i / 2 == 0 ? sign : 0.0, i / 2 == 1 ? sign : 0.0, i / 2 == 2 ? sign : 0.0);
            Vec3 block = hit(level, caster, pos, pos.add(dir.scale(WALL_RANGE)));
            if (block != null) {
                double near = 1.0 - block.distanceTo(pos) / WALL_RANGE;
                push = push.subtract(dir.scale(near * 1.6));
            }
        }
        return push;
    }

    /** Where a straight line first meets a block, or null. */
    private static Vec3 hit(Level level, Entity caster, Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                caster));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** The nearest direction made of eighths of a turn, sideways and in height. */
    private static Vec3 eighths(Vec3 v) {
        double speed = v.length();
        if (speed < 1.0e-6) {
            return v;
        }
        double eighth = Math.PI / 4;
        double yaw = Math.round(Math.atan2(v.z, v.x) / eighth) * eighth;
        double pitch = Math.round(Math.asin(Math.clamp(v.y / speed, -1.0, 1.0)) / eighth) * eighth;
        double flat = Math.cos(pitch) * speed;
        return new Vec3(Math.cos(yaw) * flat, Math.sin(pitch) * speed, Math.sin(yaw) * flat);
    }
}
