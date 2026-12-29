package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.TriggerKind;
import dev.arcana.staves.network.SparkArcPayload;
import dev.arcana.staves.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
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
 *
 * <p>Besides flying and hitting, a bolt can bounce off blocks, home in on foes, speed up, explode, dig, teleport
 * its caster, leave fire behind, land critical hits, and release a trigger payload on hit or on a timer. Each of
 * these is bounded: homing looks for a target every other tick within {@link #HOMING_RANGE}, digging breaks at most
 * {@link #DIG_MAX} blocks, and fire is placed at most once per block of travel.
 */
final class Bolt {

    /** How far homing looks for a foe, in blocks. */
    private static final double HOMING_RANGE = 10.0;
    /** Share of the way a homing bolt turns toward its target each tick, per point of homing. */
    private static final double HOMING_TURN = 0.18;
    /** Energy a bolt keeps when it bounces. */
    private static final double BOUNCE_KEEP = 0.85;
    /** A critical hit's damage multiplier. */
    private static final double CRIT_MULT = 5.0;
    /** Hardest block (destroy time) a digging bolt breaks: deepslate is 3, obsidian 50. */
    private static final float DIG_HARDNESS = 3.0f;
    private static final int DIG_MAX = 27;
    /** How long a bolt that can hit its own caster still spares them, so that it can get away from the staff. */
    private static final int CASTER_SAFE_TICKS = 6;

    private final ServerLevel level;
    private final UUID casterId;
    private final BoltParams params;
    private final double damage;
    private final TriggerKind trigger;
    private final List<Emission> payload;
    private final Set<UUID> alreadyHit = new HashSet<>();
    private final double homing;
    private final double accel;
    private final double explosion;
    private final double blastMult;
    private final double critChance;
    private final boolean fireTrail;
    private final double knockback;
    private final double returning;
    private final double gravity;
    private final boolean hitsCaster;
    private final BoltPath path;
    private Vec3 pos;
    private Vec3 vel;
    private int ticksLeft;
    private int age;
    private int pierceLeft;
    private int bouncesLeft;
    private boolean payloadFired;
    private BlockPos lastFire;

    private Bolt(ServerLevel level, UUID casterId, Vec3 pos, Vec3 vel, int lifetime, double damage, BoltParams params,
                 TriggerKind trigger, List<Emission> payload, Mods m) {
        this.level = level;
        this.casterId = casterId;
        this.pos = pos;
        this.vel = vel;
        this.ticksLeft = lifetime;
        this.damage = damage;
        this.params = params;
        this.trigger = trigger;
        this.payload = payload;
        this.pierceLeft = m.pierce();
        this.bouncesLeft = (m.noOwnBounces() ? 0 : params.bounces()) + m.bounces();
        this.gravity = BoltMotion.gravity(params, m);
        this.hitsCaster = m.hitsCaster();
        this.path = new BoltPath(m.paths(), pos, this::canHit);
        this.homing = m.homing();
        this.accel = m.accel();
        this.explosion = BoltMotion.blastRadius(params, m);
        // The game's blast damage grows with the radius, so a wider blast already has part of the multiplier.
        this.blastMult = m.harmless() || explosion <= 0 ? 0.0
                : m.damageMult() * m.blastDamage() * BoltMotion.plainBlast(params, m) / explosion;
        this.critChance = m.critChance();
        this.fireTrail = m.fireTrail();
        this.knockback = m.knockback();
        this.returning = m.returning();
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
        double speed = BoltMotion.speed(p, m);
        int life = BoltMotion.lifetime(p, m);
        double dmg = m.harmless() ? 0.0 : Math.max(0.0, (p.damage() + m.damageAdd()) * m.damageMult());
        out.add(new Bolt(level, caster.getUUID(), origin, d.scale(speed), life, dmg, p, e.trigger(), e.payload(), m));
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
        age++;
        if (homing > 0 && age % 2 == 0) {
            steer(caster);
        }

        pos = path.skip(pos, vel, age);
        vel = path.bend(level, caster, pos, vel, age);
        Vec3 from = pos;
        Vec3 to = pos.add(vel);
        BlockHitResult blockHit = level.clip(
                new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        boolean hitBlock = blockHit.getType() != HitResult.Type.MISS && !path.throughBlocks();
        Vec3 end = hitBlock ? blockHit.getLocation() : to;

        Entity target = null;
        Vec3 targetPoint = null;
        double best = Double.MAX_VALUE;
        AABB sweep = new AABB(from, end).inflate(0.5);
        Entity spared = hitsCaster && age > CASTER_SAFE_TICKS ? null : caster;
        for (Entity e : level.getEntities(spared, sweep, this::canHit)) {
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
        if (fireTrail) {
            leaveFire(caster, end);
        }

        if (target != null) {
            hurt(caster, target, targetPoint);
            alreadyHit.add(target.getUUID());
            if (pierceLeft > 0) {
                pierceLeft--;
                impact(targetPoint);
                if (trigger != TriggerKind.END) {
                    firePayload(caster, targetPoint, spawned);
                }
            } else {
                land(caster, targetPoint, null, spawned);
                return true;
            }
        } else if (hitBlock) {
            if (bouncesLeft > 0) {
                bounce(blockHit);
                return --ticksLeft <= 0 && expire(caster, spawned);
            }
            land(caster, end.subtract(vel.normalize().scale(0.1)), blockHit, spawned);
            return true;
        }

        pos = end;
        vel = vel.add(0.0, -gravity, 0.0);
        vel = BoltMotion.accelerate(vel, accel);
        if (returning > 0) {
            vel = BoltMotion.pullBack(vel, pos, caster.getBoundingBox().getCenter(), returning);
        }
        if (trigger == TriggerKind.TIMER && age >= TriggerKind.TIMER_TICKS) {
            firePayload(caster, pos, spawned);
        }
        return --ticksLeft <= 0 && expire(caster, spawned);
    }

    /** End of lifetime: a fuse explodes, a teleport bolt still moves its caster. Always returns true. */
    private boolean expire(Entity caster, List<Bolt> spawned) {
        if (params.explodeOnExpire() && explosion > 0) {
            explode(caster, pos);
        }
        if (params.effect() == BoltParams.Effect.TELEPORT) {
            teleport(caster, pos);
        }
        if (trigger == TriggerKind.TIMER || trigger == TriggerKind.END) {
            firePayload(caster, pos, spawned);
        }
        return true;
    }

    /** The bolt stops here: impact, payload, explosion, digging or teleport. {@code block} is null on an entity. */
    private void land(Entity caster, Vec3 at, BlockHitResult block, List<Bolt> spawned) {
        impact(at);
        if (explosion > 0) {
            explode(caster, at);
        }
        if (params.effect() == BoltParams.Effect.DIG && block != null) {
            dig(caster, block.getLocation().add(vel.normalize().scale(0.3)));
        }
        if (params.effect() == BoltParams.Effect.TELEPORT) {
            teleport(caster, at);
        }
        firePayload(caster, at, spawned);
    }

    private void bounce(BlockHitResult hit) {
        Direction face = hit.getDirection();
        Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        vel = vel.subtract(n.scale(2.0 * vel.dot(n))).scale(BOUNCE_KEEP);
        pos = hit.getLocation().add(n.scale(0.05));
        bouncesLeft--;
        if (vel.lengthSqr() > 0.04) {
            level.sendParticles(McUtil.particle(params.particle()), McUtil.x(pos), McUtil.y(pos), McUtil.z(pos),
                    3, 0.05, 0.05, 0.05, 0.02);
        }
    }

    boolean isNear(Level where, Vec3 at, double range) {
        return where == level && pos.distanceToSqr(at) <= range * range;
    }

    /** Kicked away: only a bomb on a fuse is solid enough. Its fuse keeps burning. */
    boolean kick(ServerLevel where, Vec3 foot, double radius, Vec3 velocity) {
        if (!isBombIn(where) || pos.distanceToSqr(foot) > radius * radius) {
            return false;
        }
        vel = velocity;
        return true;
    }

    boolean isBombIn(ServerLevel where) {
        return where == level && params.explodeOnExpire();
    }

    Vec3 pos() {
        return pos;
    }

    /** Turns toward the nearest foe in front of the bolt, keeping its speed. */
    private void steer(Entity caster) {
        double speed = vel.length();
        if (speed < 1.0e-6) {
            return;
        }
        Vec3 dir = vel.scale(1.0 / speed);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : level.getEntities(caster, new AABB(pos, pos).inflate(HOMING_RANGE), this::canHit)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(pos);
            double dist = to.length();
            if (dist > HOMING_RANGE || to.dot(dir) < -0.2 * dist) {
                continue; // too far, or well behind the bolt
            }
            if (dist < bestScore) {
                bestScore = dist;
                best = (LivingEntity) e;
            }
        }
        if (best == null) {
            return;
        }
        Vec3 want = best.getBoundingBox().getCenter().subtract(pos).normalize();
        double turn = Math.min(1.0, HOMING_TURN * homing * 2.0); // every other tick, so twice the share
        Vec3 d = dir.add(want.subtract(dir).scale(turn)).normalize();
        vel = d.scale(speed);
    }

    private boolean canHit(Entity e) {
        if (!(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator() || alreadyHit.contains(e.getUUID())) {
            return false;
        }
        return CastManager.FRIENDLY_FIRE || !(e instanceof Player) || e.getUUID().equals(casterId);
    }

    private void hurt(Entity caster, Entity target, Vec3 at) {
        if (!(target instanceof LivingEntity living) || damage <= 0.0) {
            return;
        }
        double dmg = damage;
        if (critChance > 0 && ThreadLocalRandom.current().nextDouble() < critChance) {
            dmg *= CRIT_MULT;
            level.sendParticles(ParticleTypes.CRIT, McUtil.x(at), McUtil.y(at), McUtil.z(at), 24, 0.3, 0.3, 0.3, 0.4);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, McUtil.x(at), McUtil.y(at), McUtil.z(at), 12, 0.3, 0.3,
                    0.3, 0.3);
        }
        // Checked against the 26.3 jar: DamageSources.indirectMagic, hurtServer, igniteForSeconds(float).
        DamageSource source = new BoltHit(level.damageSources().indirectMagic(caster, caster), at);
        living.hurtServer(level, source, (float) dmg);
        if (knockback > 0) {
            // On top of the push every hit gives, along the bolt's path. It respects knockback resistance.
            Vec3 way = vel.normalize();
            living.knockback(knockback, -way.x, -way.z, source, (float) dmg);
        }
        if (params.igniteSeconds() > 0) {
            living.igniteForSeconds(params.igniteSeconds());
        }
    }

    /**
     * Explodes, breaking blocks like TNT (the tntExplodes rule applies). It hurts mobs, its caster if the spell says so
     * ({@link BoltParams#blastHurtsCaster}), and other players only with friendly fire on.
     *
     * <p>The game never hurts or pushes the entity an explosion comes from. So for a blast that spares its caster, that
     * is the caster. For one that doesn't, a TNT entity that is never added to the world stands in for the bolt, with
     * the caster as its owner: as with TNT the caster lit, broken ores still drop experience and TNT set off by the
     * blast still belongs to the caster.
     */
    private void explode(Entity caster, Vec3 at) {
        ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion e, Entity entity) {
                return (CastManager.FRIENDLY_FIRE || !(entity instanceof Player) || entity == caster)
                        && super.shouldDamageEntity(e, entity);
            }

            @Override
            public float getEntityDamageAmount(Explosion e, Entity entity, float exposure) {
                return (float) (super.getEntityDamageAmount(e, entity, exposure) * blastMult);
            }
        };
        DamageSource source = SpellDamage.blast(level, caster);
        Entity from = !params.blastHurtsCaster() ? caster : new PrimedTnt(level, McUtil.x(at), McUtil.y(at),
                McUtil.z(at), caster instanceof LivingEntity living ? living : null);
        level.explode(from, source, rules, McUtil.x(at), McUtil.y(at), McUtil.z(at), (float) explosion, false,
                Level.ExplosionInteraction.TNT);
    }

    /** Breaks soft blocks within the dig radius (not block entities, not past deepslate, not where not allowed). */
    private void dig(Entity caster, Vec3 at) {
        double r = Math.max(0.5, params.effectPower());
        int span = (int) Math.ceil(r);
        BlockPos centre = BlockPos.containing(at);
        int broken = 0;
        for (int dx = -span; dx <= span && broken < DIG_MAX; dx++) {
            for (int dy = -span; dy <= span && broken < DIG_MAX; dy++) {
                for (int dz = -span; dz <= span && broken < DIG_MAX; dz++) {
                    BlockPos bp = centre.offset(dx, dy, dz);
                    if (Vec3.atCenterOf(bp).distanceTo(at) > r + 0.5) {
                        continue;
                    }
                    BlockState state = level.getBlockState(bp);
                    float hard = state.getDestroySpeed(level, bp);
                    if (state.isAir() || state.hasBlockEntity() || hard < 0 || hard > DIG_HARDNESS
                            || !level.mayInteract(caster, bp)) {
                        continue;
                    }
                    if (level.destroyBlock(bp, true, caster)) {
                        broken++;
                    }
                }
            }
        }
    }

    /** Moves the caster to where the bolt landed (a player only), feet just below the point. */
    private void teleport(Entity caster, Vec3 at) {
        if (!(caster instanceof ServerPlayer player) || player.level() != level) {
            return;
        }
        Vec3 from = player.position();
        Vec3 dest = at.subtract(0.0, 0.5, 0.0);
        if (!level.getBlockState(BlockPos.containing(dest)).getCollisionShape(level, BlockPos.containing(dest))
                .isEmpty()) {
            dest = at; // landed on a floor: stand on it
        }
        player.teleportTo(level, McUtil.x(dest), McUtil.y(dest), McUtil.z(dest), Set.of(), player.getYRot(),
                player.getXRot(), true);
        player.resetFallDistance();
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.2f);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.2f);
        level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1.0, from.z, 30, 0.3, 0.6, 0.3, 0.4);
    }

    /** Sets fire in the air just below the bolt's path where fire can burn, once per block. */
    private void leaveFire(Entity caster, Vec3 at) {
        BlockPos bp = BlockPos.containing(at);
        if (bp.equals(lastFire)) {
            return;
        }
        lastFire = bp;
        for (int down = 0; down < 3; down++) {
            BlockPos p = bp.below(down);
            if (!level.getBlockState(p).isAir()) {
                return;
            }
            if (!level.getBlockState(p.below()).isAir()) {
                if (BaseFireBlock.canBePlacedAt(level, p, Direction.UP) && level.mayInteract(caster, p)) {
                    level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                }
                return;
            }
        }
    }

    private void firePayload(Entity caster, Vec3 at, List<Bolt> spawned) {
        if (payloadFired || payload.isEmpty()) {
            return;
        }
        payloadFired = true;
        Vec3 dir = vel.lengthSqr() > 1.0e-8 ? vel.normalize() : new Vec3(0, 0, 1);
        for (int i = 0; i < payload.size(); i++) {
            Emission e = payload.get(i);
            spawn(level, caster, at, Aim.of(dir, payload, i), e, 0.0, spawned);
            releaseEffect(at, e);
        }
    }

    /**
     * Shows that a trigger released its payload: a flash and a burst in the payload spell's colour, and a chime.
     * As in Noita, a payload released at a wall flies on in the bolt's direction and so hits the same wall at once;
     * without this cue it would vanish into the first bolt's impact.
     */
    private void releaseEffect(Vec3 at, Emission e) {
        BoltParams p = e.spell().bolt();
        String key = p == null ? "" : p.particle();
        int rgb = McUtil.releaseColour(key);
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH,
                        (rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f),
                McUtil.x(at), McUtil.y(at), McUtil.z(at), 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(McUtil.releaseBurst(key), McUtil.x(at), McUtil.y(at), McUtil.z(at),
                10, 0.15, 0.15, 0.15, 0.12);
        ModSounds.play(level, at, ModSounds.cast(key), 0.8f); // the payload's own cast sound
    }

    private void trail(Vec3 from, Vec3 to) {
        if (McUtil.lightning(params.particle())) {
            // Drawn by each client as a small lightning streak (client/SparkArcs): one packet, no particles.
            SparkArcPayload.send(level, from, to, false);
            return;
        }
        ParticleOptions particle = McUtil.particle(params.particle());
        ParticleOptions accent = McUtil.accent(params.particle());
        Vec3 seg = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(seg.length() / McUtil.trailSpacing(params.particle())));
        // From 1: the start point was this bolt's end point last tick, already drawn.
        for (int i = 1; i <= steps; i++) {
            Vec3 pt = from.add(seg.scale(i / (double) steps));
            level.sendParticles(particle, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.02, 0.02, 0.02, 0.0);
            if (accent != null && i % 2 == 0) {
                level.sendParticles(accent, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.08, 0.08, 0.08, 0.06);
            }
        }
    }

    private void impact(Vec3 at) {
        ModSounds.play(level, at, ModSounds.impact(params.particle()), 0.9f);
        if (McUtil.lightning(params.particle())) {
            SparkArcPayload.send(level, at, at, true);
            return;
        }
        level.sendParticles(McUtil.particle(params.particle()),
                McUtil.x(at), McUtil.y(at), McUtil.z(at), McUtil.impactCount(params.particle()), 0.2, 0.2, 0.2, 0.06);
        ParticleOptions accent = McUtil.accent(params.particle());
        if (accent != null) {
            level.sendParticles(accent, McUtil.x(at), McUtil.y(at), McUtil.z(at), 8, 0.25, 0.25, 0.25, 0.15);
        }
    }
}
