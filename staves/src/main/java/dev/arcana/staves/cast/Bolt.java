package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Mods;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A spell bolt simulated entirely on the server and drawn with vanilla particles.
 * It is not an entity: nothing is registered, nothing is sent to clients except particles,
 * and there is no renderer to keep in step with Minecraft's rendering changes.
 */
final class Bolt {
    private static final double TRAIL_SPACING = 0.6;

    private final ServerLevel level;
    private final UUID casterId;
    private final BoltParams params;
    private final double damage;
    private final List<Emission> payload;
    private final Set<UUID> alreadyHit = new HashSet<>();
    private Vec3 pos;
    private Vec3 vel;
    private int ticksLeft;
    private int pierceLeft;
    private boolean payloadFired;

    private Bolt(ServerLevel level, UUID casterId, Vec3 pos, Vec3 vel, int lifetime, double damage,
                 BoltParams params, List<Emission> payload, int pierce) {
        this.level = level;
        this.casterId = casterId;
        this.pos = pos;
        this.vel = vel;
        this.ticksLeft = lifetime;
        this.damage = damage;
        this.params = params;
        this.payload = payload;
        this.pierceLeft = pierce;
    }

    /** Creates a bolt for one emission and adds it to {@code out} (unless the global cap is reached). */
    static void spawn(ServerLevel level, Entity caster, Vec3 origin, Vec3 dir, Emission e,
                      double staffSpreadDeg, List<Bolt> out) {
        BoltParams p = e.spell().bolt();
        if (p == null) {
            return; // not a bolt spell: utility, area and summon spells arrive in later phases
        }
        if (!CastManager.hasRoom(out.size())) {
            return;
        }
        Mods m = e.mods();
        double spread = Math.max(0.0, staffSpreadDeg + m.spreadAddDeg());
        Vec3 d = withSpread(dir, spread);
        double speed = p.speed() * m.speedMult();
        int life = Math.max(1, (int) Math.round(p.lifetimeTicks() * m.lifetimeMult()));
        double dmg = Math.max(0.0, (p.damage() + m.damageAdd()) * m.damageMult());
        out.add(new Bolt(level, caster.getUUID(), origin, d.scale(speed), life, dmg, p, e.payload(), m.pierce()));
    }

    /** A random direction inside a cone of the given total angle around {@code dir}. */
    static Vec3 withSpread(Vec3 dir, double spreadDeg) {
        Vec3 look = dir.normalize();
        if (spreadDeg <= 0.0) {
            return look;
        }
        Vec3 up = Math.abs(McUtil.y(look)) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = look.cross(up).normalize();
        Vec3 realUp = right.cross(look).normalize();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double phi = Math.toRadians(spreadDeg / 2.0) * Math.sqrt(r.nextDouble());
        double theta = r.nextDouble() * Math.PI * 2.0;
        return look.scale(Math.cos(phi))
                .add(right.scale(Math.sin(phi) * Math.cos(theta)))
                .add(realUp.scale(Math.sin(phi) * Math.sin(theta)))
                .normalize();
    }

    /** Advances one tick. Returns true when the bolt is finished. Trigger payload bolts go into {@code spawned}. */
    boolean tick(List<Bolt> spawned) {
        Entity caster = level.getEntity(casterId);
        if (caster == null) {
            return true;
        }

        Vec3 from = pos;
        Vec3 to = pos.add(vel);
        BlockHitResult blockHit = level.clip(
                new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
        Vec3 end = hitBlock ? blockHit.getLocation() : to;

        Entity target = null;
        Vec3 targetPoint = null;
        double best = Double.MAX_VALUE;
        AABB sweep = new AABB(from, end).inflate(0.5);
        for (Entity e : level.getEntities(caster, sweep, this::canHit)) {
            Optional<Vec3> p = e.getBoundingBox().inflate(0.3).clip(from, end);
            if (p.isPresent()) {
                double d = from.distanceToSqr(p.get());
                if (d < best) {
                    best = d;
                    target = e;
                    targetPoint = p.get();
                }
            }
        }

        trail(from, end);

        if (target != null) {
            hurt(caster, target);
            alreadyHit.add(target.getUUID());
            impact(targetPoint);
            firePayload(caster, targetPoint, spawned);
            if (pierceLeft > 0) {
                pierceLeft--;
            } else {
                return true;
            }
        } else if (hitBlock) {
            Vec3 back = end.subtract(vel.normalize().scale(0.1));
            impact(back);
            firePayload(caster, back, spawned);
            return true;
        }

        pos = end;
        vel = vel.add(0.0, -params.gravity(), 0.0);
        return --ticksLeft <= 0;
    }

    private boolean canHit(Entity e) {
        if (!(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator() || alreadyHit.contains(e.getUUID())) {
            return false;
        }
        return CastManager.FRIENDLY_FIRE || !(e instanceof Player);
    }

    private void hurt(Entity caster, Entity target) {
        if (!(target instanceof LivingEntity living) || damage <= 0.0) {
            return;
        }
        // Checked against the 26.3 jar: DamageSources.indirectMagic, hurtServer, igniteForSeconds(float).
        DamageSource source = level.damageSources().indirectMagic(caster, caster);
        living.hurtServer(level, source, (float) damage);
        if (params.igniteSeconds() > 0) {
            living.igniteForSeconds(params.igniteSeconds());
        }
    }

    private void firePayload(Entity caster, Vec3 at, List<Bolt> spawned) {
        if (payloadFired || payload.isEmpty()) {
            return;
        }
        payloadFired = true;
        Vec3 dir = vel.normalize();
        for (Emission e : payload) {
            spawn(level, caster, at, dir, e, 0.0, spawned);
        }
    }

    /** Static filaments drawn this server tick, across all bolts; reset by CastManager each tick (rule 6: bounded). */
    static int filamentsThisTick = 0;
    private static final int FILAMENT_BUDGET = 48;
    private static final int FILAMENT_SEGMENTS = 5;

    /**
     * Plasma-globe static: one or two jagged filaments reaching out from the bolt in random directions, each a few
     * short kinked segments of thin pale dust with a brighter tip, sometimes forking. Drawn fresh every tick at the
     * bolt's new position, so they flicker as it flies. Shared per-tick budget keeps a screen full of sparks cheap.
     */
    private void crackle(Vec3 at) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int count = r.nextInt(3) == 0 ? 2 : 1;
        for (int f = 0; f < count && filamentsThisTick < FILAMENT_BUDGET; f++) {
            filamentsThisTick++;
            Vec3 dir = randomUnit(r);
            double len = 0.35 + r.nextDouble() * 0.4;
            Vec3 pt = at;
            for (int s = 1; s <= FILAMENT_SEGMENTS; s++) {
                // Each segment kinks away from the main direction, like an arc wandering through the gas.
                Vec3 kink = dir.add(randomUnit(r).scale(0.75)).normalize();
                pt = pt.add(kink.scale(len / FILAMENT_SEGMENTS));
                boolean tip = s == FILAMENT_SEGMENTS;
                level.sendParticles(tip ? McUtil.STATIC_TIP : McUtil.STATIC_STRAND,
                        McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.0, 0.0, 0.0, 0.0);
                if (s == 3 && r.nextInt(3) == 0) {
                    // A short fork off the middle of the strand.
                    Vec3 fork = pt.add(dir.add(randomUnit(r)).normalize().scale(len * 0.3));
                    level.sendParticles(McUtil.STATIC_TIP, McUtil.x(fork), McUtil.y(fork), McUtil.z(fork), 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static Vec3 randomUnit(ThreadLocalRandom r) {
        Vec3 v;
        do {
            v = new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1);
        } while (v.lengthSqr() > 1.0 || v.lengthSqr() < 1.0e-4);
        return v.normalize();
    }

    private void trail(Vec3 from, Vec3 to) {
        ParticleOptions particle = McUtil.particle(params.particle());
        ParticleOptions accent = McUtil.accent(params.particle());
        Vec3 seg = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(seg.length() / TRAIL_SPACING));
        for (int i = 0; i <= steps; i++) {
            Vec3 pt = from.add(seg.scale(i / (double) steps));
            level.sendParticles(particle, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.02, 0.02, 0.02, 0.0);
            if (accent != null && i % 2 == 0) {
                level.sendParticles(accent, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.08, 0.08, 0.08, 0.06);
            }
        }
        if (McUtil.crackles(params.particle())) {
            crackle(to);
        }
    }

    private void impact(Vec3 at) {
        level.sendParticles(McUtil.particle(params.particle()),
                McUtil.x(at), McUtil.y(at), McUtil.z(at), 10, 0.2, 0.2, 0.2, 0.06);
        ParticleOptions accent = McUtil.accent(params.particle());
        if (accent != null) {
            level.sendParticles(accent, McUtil.x(at), McUtil.y(at), McUtil.z(at), 8, 0.25, 0.25, 0.25, 0.15);
        }
    }
}
