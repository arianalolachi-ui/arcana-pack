package dev.arcana.staves.cast;

import dev.arcana.staves.block.PassingBlock;
import dev.arcana.staves.engine.Area;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Curse;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Guard;
import dev.arcana.staves.engine.Lifetime;
import dev.arcana.staves.engine.Matter;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Tint;
import dev.arcana.staves.engine.TriggerKind;
import dev.arcana.staves.network.SparkArcPayload;
import dev.arcana.staves.registry.ModSounds;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import dev.arcana.staves.rules.GodMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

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
final class Bolt implements AirBolt {

    /** How far homing looks for a foe, in blocks. */
    private static final double HOMING_RANGE = 10.0;
    /** Share of the way a homing bolt turns toward its target each tick, per point of homing. */
    private static final double HOMING_TURN = 0.18;
    /** A critical hit's damage multiplier. */
    private static final double CRIT_MULT = 5.0;
    /** Hardest block (destroy time) a digging bolt breaks: deepslate is 3, obsidian 50. */
    private static final float DIG_HARDNESS = 3.0f;
    /** Harder than that, but not for {@link BoltParams.Effect#DIG_HARD}. */
    static final TagKey<Block> HARD_ROCK = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("arcana_staves", "hard_rock"));
    /** What a charge adds to a hit; those it leaps to lose twice as much. And how far it leaps. */
    private static final double CHARGE_HURTS = 1.5;
    private static final double CHARGE_LEAPS = 4.0;
    private static final int DIG_MAX = 27;
    /** How many specks each ball of a ring gets a tick. */
    private static final int RING_DOTS = 5;
    private static final int RING_REST = 7;
    private static final int SHIELD_DOTS = 40;
    /** Radius of the pit that opens under a rain of worms. As far as a Last Dawn reaches. */
    private static final double PIT = 14.0;
    /** Ticks someone stays a sheep. */
    private static final int CHANGED = 200;
    private static final double SWARM_JITTER = 0.07;
    private static final double SWARM_DRAG = 0.9;
    private static final double SWARM_PULL = 0.045;
    private static final float RING_DAMAGE = 1.2F;
    /** The fastest a shot goes, more or less: how far outside a shield it has to be looked for. */
    private static final double SHOT_SPEED = 4.0;
    /** What a giant hole cuts away in one turn. */
    private static final int DIG_MAX_GIANT = 120;
    private static final double GIANT = 3.0;
    /** The least health it costs to erase everyone around. */
    private static final float ERASE_PRICE = 12.5F;
    /** How fast a rock has to move to hurt, in blocks a tick. */
    private static final double ROCK_HURTS = 0.35;
    /** Ticks between two looks at whether the ground is still there, and between two glints, of a thing at rest. */
    private static final int REST_CHECK = 3;
    /** Ticks until a thing that waits for visitors is armed. */
    private static final int ARMING = 40;
    /** Widest area whose edge is shown. */
    private static final double DRAWN_RADIUS = 6.0;
    /** How long a barrier leaves alone whoever it has just hurt, in ticks. */
    private static final int BARRIER_REST = 10;
    private static final int BARRIER_DOTS = 40;
    private static final int CAGE_DOTS = 90;
    /** How far above the caster's aim a cloud hangs, in blocks. */
    private static final double OVERHEAD = 4.4;
    private static final int CRUMBLE_MAX = 48;
    /** How long a bolt that can hit its own caster still spares them, so that it can get away from the staff. */
    private static final int CASTER_SAFE_TICKS = 6;

    private final ServerLevel level;
    private final UUID casterId;
    private final BoltParams params;
    private final BoltLook look;
    private double damage;
    private final TriggerKind trigger;
    private final List<Emission> payload;
    /** Creatures it has hurt, and how old it was then. */
    private final Map<UUID, Integer> alreadyHit = new HashMap<>();
    private final Mods mods;
    private final double homing;
    private final double explosion;
    private final double blastMult;
    private final double critChance;
    private final boolean fireTrail;
    private final double knockback;
    private final double returning;
    private final boolean hitsCaster;
    private final BoltPath path;
    private final BoltExtras extras;
    /** Of a shield, else null. */
    private final Guard guard;
    private Vec3 pos;
    private Vec3 vel;
    private int ticksLeft;
    private boolean endless;
    private int age;
    private int pierceLeft;
    private int bouncesLeft;
    private boolean payloadFired;
    /** Stopped by a shield. */
    private boolean gone;
    /** Lies still on the ground. */
    private boolean resting;
    /** On the ground and going on along it by {@link #stride} a tick (Flight.runs). */
    private boolean running;
    private Vec3 stride = Vec3.ZERO;
    /** What a vacuum has taken in (Matter.How.SUCK). */
    private final List<BlockState> held = new ArrayList<>();
    /** A blast, a visitor or its caster has set it off. */
    private boolean setOff;
    private boolean stopped;
    /** What it is tied to, or null. */
    private Anchor anchor;
    /** Where it was aimed: what a payload follows when the bolt itself doesn't move. */
    private Vec3 heading;
    private BlockPos lastFire;

    /** Moves a bolt instead of its own flight. */
    @FunctionalInterface
    interface Anchor {
        /** Where the bolt has to be, or null if there is nothing left to hold it: then it ends. */
        Vec3 at(int age);
    }

    private Bolt(ServerLevel level, UUID casterId, Vec3 pos, Vec3 vel, int lifetime, double damage, BoltParams params,
                 TriggerKind trigger, List<Emission> payload, Mods m) {
        this.level = level;
        this.casterId = casterId;
        this.pos = pos;
        this.vel = vel;
        this.heading = vel;
        this.ticksLeft = lifetime;
        this.endless = lifetime == Lifetime.ENDLESS;
        this.damage = damage;
        this.params = params;
        this.look = BoltLook.of(params.particle());
        this.trigger = trigger;
        this.payload = payload;
        this.mods = m;
        this.pierceLeft = params.flight().pierce() + m.pierce();
        this.bouncesLeft = BoltMotion.bounces(params, m);
        this.hitsCaster = params.flight().reckless() || m.hitsCaster();
        this.extras = new BoltExtras(m);
        this.path = new BoltPath(m.paths(), pos, this::canHit);
        this.homing = params.flight().homing() + m.homing();
        this.explosion = BoltMotion.blastRadius(params, m);
        // The game's blast damage grows with the radius, so a wider blast already has part of the multiplier.
        this.blastMult = m.harmless() || explosion <= 0 ? 0.0
                : m.damageMult() * m.blastDamage() * BoltMotion.plainBlast(params, m) / explosion;
        this.critChance = m.critChance();
        this.fireTrail = m.fireTrail();
        this.knockback = params.flight().knockback() + m.knockback();
        this.returning = m.returning();
        this.guard = Guard.of(params.area());
    }

    /** Creates the bolts of one emission and adds them to {@code out}, as far as the global cap allows. */
    static void spawn(ServerLevel level, Entity caster, Vec3 origin, Vec3 dir, Emission e,
                      double staffSpreadDeg, List<Bolt> out) {
        BoltParams p = e.spell().bolt();
        if (p == null) {
            return; // not a bolt spell: utility, area and summon spells arrive in later phases
        }
        Mods m = e.mods();
        double spread = Math.max(0.0, staffSpreadDeg + m.spreadAddDeg());
        double speed = BoltMotion.speed(p, m);
        int life = BoltMotion.lifetime(p, m);
        double dmg = m.harmless() ? 0.0 : Math.max(0.0, (p.damage() + m.damageAdd()) * m.damageMult());
        if (m.fromCaster()) {
            origin = caster.getBoundingBox().getCenter();
        }
        for (int i = 0; i < p.flight().count() && CastManager.hasRoom(out.size()); i++) {
            Vec3 d = withSpread(withSpread(dir, spread), p.flight().fanDeg());
            Bolt bolt = new Bolt(level, caster.getUUID(), origin, d.scale(speed), life, dmg, p, e.trigger(),
                    e.payload(), m);
            bolt.heading = d;
            out.add(bolt);
            if (bolt.isEndless()) {
                GodMessages.IMPRESSED.sayOnce(level.getServer());
            }
        }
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
        if (gone) {
            return true;
        }
        Entity caster = level.getEntity(casterId);
        if (caster == null || stopped) {
            return true;
        }
        boolean over = step(caster, spawned);
        while (!over && params.flight().instant()) {
            over = step(caster, spawned);
        }
        stopped |= over;
        return over;
    }

    private boolean step(Entity caster, List<Bolt> spawned) {
        age++;
        if (extras.fly(this, level, caster, age, spawned)) {
            return true;
        }
        if (params.effect() == BoltParams.Effect.VANISH) {
            if (caster instanceof LivingEntity who && !Absence.keep(level, who, endless)) {
                return true;
            }
        } else if (params.effect() == BoltParams.Effect.FINALE) {
            Finale.tick(this, level, caster, age, spawned);
        }
        if (anchor != null) {
            Vec3 at = anchor.at(age);
            if (at == null) {
                return expire(caster, spawned);
            }
            vel = at.subtract(pos);
            resting = false;
        }
        Matter matter = params.matter();
        if (matter != null && matter.works()) {
            if (age == 1 && matter.how() == Matter.How.DRIP) {
                pos = overhead();
            }
            if (age % matter.every() == 0) {
                Matters.work(level, caster, pos, matter, age, held);
            }
            if (age % 2 == 0) {
                if (matter.how() == Matter.How.DRIP) { // a flat cloud
                    double wide = Math.max(matter.radius(), 1.0) * 0.5;
                    level.sendParticles(look.trail(), pos.x, pos.y, pos.z, 14, wide, 0.15, wide, 0.0);
                } else {
                    shell(pos, matter.radius(), 6);
                }
            }
        }
        if (params.area().waits()) {
            watch();
        } else if (params.area() != Area.NONE && age % params.area().every() == 0) {
            if (params.area().eats() > 0) {
                dig(caster, pos.add(vel), params.area().eats(), false);
                if (params.flight().ghost() && damage > 0.0 && age % 6 == 0) {
                    for (LivingEntity e : Areas.inside(level, pos, params.area().eats())) {
                        if (canHit(e)) { // its caster as well
                            hurt(caster, e, e.getBoundingBox().getCenter());
                        }
                    }
                }
            }
            switch (params.area().kind()) {
                case EMIT -> emit(spawned);
                case BLASTS -> barrage(caster, spawned);
                case TURN -> CastManager.turn(this, params.shards().bolt(), params.area().radius(), spawned);
                case RAIN -> rain(caster, spawned);
                case FLOOR, WALL, CAGE -> barrier(caster);
                case TRAIL -> shard(randomSpot(params.area().radius()), Vec3.ZERO, spawned);
                case SHIELD, RING -> guard(caster);
                case STRIKE -> strike(spawned);
                case LASH -> lash(caster, spawned);
                case WORMS -> worms(caster);
                case BEND -> {
                    for (OtherShots.Shot shot : CastManager.shots(level, this, pos, params.area().radius())) {
                        shot.send(shot.velocity().add(Areas.pull(pos, shot.pos(), params.area().radius(),
                                -params.area().power())));
                    }
                }
                default -> Areas.act(level, this, caster, pos, params.area(), mods.harmless() ? 0.0 : mods.damageMult());
            }
        }
        if (guard != null && guard.spent()) {
            return expire(caster, spawned);
        }
        if (params.area().barrier()) {
            if (age % 2 == 0) {
                sheet();
            }
        } else if (params.area().kind() == Area.Kind.RING) {
            for (int i = 0; i < guard.parts(); i++) {
                if (guard.up(i)) {
                    shell(pos.add(guard.x(i), 0.0, guard.z(i)), guard.radius(), RING_DOTS);
                }
            }
        } else if (params.area().radius() <= DRAWN_RADIUS && params.area().kind() != Area.Kind.RAIN && age % 2 == 0) {
            shell(pos, params.area().radius(), params.area().kind() == Area.Kind.SHIELD ? SHIELD_DOTS : 14);
        } else if (params.area().eats() >= 1.0 && params.flight().ghost()) {
            shell(pos, params.area().eats(), 8);
        }
        if (running) {
            run();
            return timeUp() && expire(caster, spawned);
        }
        if (resting) {
            if (age % REST_CHECK == 0) {
                resting = supported();
                lie();
            }
            return timeUp() && expire(caster, spawned);
        }
        if (homing > 0 && age % 2 == 0) {
            steer(caster);
        }

        if (params.effect() == BoltParams.Effect.SWARM) {
            buzz(caster);
        }
        pos = path.skip(pos, vel, age);
        vel = path.bend(level, caster, pos, vel, age);
        Vec3 from = pos;
        Vec3 to = pos.add(vel);
        BlockHitResult blockHit = params.flight().ghost() ? null : level.clip(
                new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        boolean hitBlock = blockHit != null && blockHit.getType() != HitResult.Type.MISS && !path.throughBlocks();
        if (hitBlock && mods.throughBlocks()) {
            hitBlock = false;
            vel = BoltMotion.inBlocks(vel);
        }
        Vec3 end = hitBlock ? blockHit.getLocation() : to;

        Entity target = null;
        Vec3 targetPoint = null;
        double best = Double.MAX_VALUE;
        double reach = 0.3 + params.flight().size() + params.flight().growth() * age;
        AABB sweep = new AABB(from, end).inflate(reach + 0.2);
        boolean touches = !params.flight().ghost() && params.area().kind() != Area.Kind.TRAIL
                && (!params.flight().rests() || damage > 0.0 && vel.length() > ROCK_HURTS);
        Entity spared = hitsCaster && age > CASTER_SAFE_TICKS ? null : caster;
        for (Entity e : touches ? level.getEntities(spared, sweep, this::canHit) : List.<Entity>of()) {
            AABB box = e.getBoundingBox().inflate(reach);
            Optional<Vec3> p = box.contains(from) ? Optional.of(from) : box.clip(from, end);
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
            touch(caster, target);
            LivingEntity struck = (LivingEntity) target;
            if (mods.chill() > 0) {
                Areas.chill(struck, caster, mods.chill());
            }
            if (mods.ignite() > 0) {
                struck.igniteForSeconds(mods.ignite());
            }
            shock(caster, struck);
            Curses.lay(struck, mods.curses(), caster);
            extras.touched(this, level, struck, spawned);
            alreadyHit.put(target.getUUID(), age);
            if (pierceLeft > 0) {
                pierceLeft--;
                impact(targetPoint);
                if (trigger != TriggerKind.EXPIRE) {
                    firePayload(caster, targetPoint, spawned);
                }
                if (params.effect() == BoltParams.Effect.LEAP) {
                    return !leap(caster, target) || timeUp() && expire(caster, spawned);
                }
            } else {
                land(caster, targetPoint, null, spawned);
                return true;
            }
        } else if (hitBlock) {
            if (params.flight().rests()) {
                tumble(blockHit);
                return timeUp() && expire(caster, spawned);
            }
            if (bouncesLeft > 0) {
                bounce(blockHit);
                extras.bounced(this, spawned);
                return timeUp() && expire(caster, spawned);
            }
            land(caster, end.subtract(vel.normalize().scale(0.1)), blockHit, spawned);
            return true;
        }

        pos = end;
        vel = BoltMotion.advance(vel, params, mods);
        if (returning > 0) {
            vel = BoltMotion.pullBack(vel, pos, caster.getBoundingBox().getCenter(), returning);
        }
        if (trigger == TriggerKind.TIMER && age >= TriggerKind.TIMER_TICKS) {
            firePayload(caster, pos, spawned);
        }
        return timeUp() && expire(caster, spawned);
    }

    private boolean timeUp() {
        return !endless && --ticksLeft <= 0;
    }

    /** A shot that modifiers made last for ever; not somebody's absence, which nobody else has a part in. */
    boolean isEndless() {
        return endless && !stopped && params.effect() != BoltParams.Effect.VANISH;
    }

    /** Ends it without anything happening. */
    void drop() {
        stopped = true;
    }

    /** Whether no player is left within {@code range}: Noita forgets such a shot as well. */
    boolean isForgotten(double range) {
        return level.players().stream().noneMatch(p -> p.position().distanceToSqr(pos) <= range * range);
    }

    /** End of lifetime: a fuse explodes, a teleport bolt still moves its caster. Always returns true. */
    private boolean expire(Entity caster, List<Bolt> spawned) {
        if (params.explodeOnExpire() && explosion > 0 && (setOff || !params.area().waits())) {
            explode(caster, pos, spawned);
        }
        if (params.effect() == BoltParams.Effect.DETONATE) {
            CastManager.setOff(level, pos, params.effectPower(), casterId);
        }
        if (scatters() && params.explosion() <= 0) {
            scatter(pos, spawned);
        }
        moveCaster(caster, pos);
        build(caster, pos);
        great(caster, pos);
        leaveMatter(caster, pos);
        if (params.effect() == BoltParams.Effect.SEEK) {
            List<LivingEntity> foes = Areas.inside(level, pos, params.effectPower()).stream()
                    .filter(e -> e != caster && canHit(e)).toList();
            if (!foes.isEmpty()) {
                pos = foes.get(ThreadLocalRandom.current().nextInt(foes.size())).getBoundingBox().getCenter();
            }
        }
        if (trigger == TriggerKind.TIMER || trigger == TriggerKind.EXPIRE) {
            firePayload(caster, pos, spawned);
        }
        extras.ended(this, pos, null, spawned);
        return true;
    }

    /** The bolt stops here: impact, payload, explosion, digging or teleport. {@code block} is null on an entity. */
    private void land(Entity caster, Vec3 at, BlockHitResult block, List<Bolt> spawned) {
        impact(at);
        if (explosion > 0) {
            explode(caster, at, spawned);
        } else if (scatters()) {
            scatter(at, spawned);
        }
        if ((params.effect() == BoltParams.Effect.DIG || params.effect() == BoltParams.Effect.DIG_HARD) && block != null) {
            dig(caster, block.getLocation().add(vel.normalize().scale(0.3)), Math.max(0.5, params.effectPower()), true);
        }
        if (params.effect() == BoltParams.Effect.CRUMBLE && block != null) {
            crumble(caster, block.getLocation(), params.effectPower());
        }
        moveCaster(caster, at);
        build(caster, at);
        great(caster, at);
        leaveMatter(caster, at);
        firePayload(caster, at, spawned);
        extras.ended(this, at, block == null ? null : block.getDirection().getUnitVec3(), spawned);
    }

    /** A thing with weight hits the ground or a wall: it bounces dully, slides a little and comes to rest. */
    private void tumble(BlockHitResult hit) {
        Vec3 n = hit.getDirection().getUnitVec3();
        if (params.flight().runs() > 0 && n.y > 0.5) {
            Vec3 way = new Vec3(vel.x, 0.0, vel.z);
            stride = (way.lengthSqr() < 1.0e-6 ? facing() : way.normalize()).scale(params.flight().runs());
            pos = hit.getLocation().add(n.scale(0.1));
            running = true;
            return;
        }
        vel = BoltMotion.tumble(vel, n);
        pos = hit.getLocation().add(n.scale(0.1));
        resting = vel == Vec3.ZERO;
    }

    /**
     * One tick along the ground. What is alive climbs a step of one block and turns round at a wall; anything else
     * stops there. Past an edge it falls, and goes on where it lands.
     */
    private void run() {
        Vec3 from = pos;
        boolean alive = params.area().waits();
        Vec3 ahead = stride.add(stride.normalize().scale(0.3));
        if (free(pos.add(0.0, 0.3, 0.0), ahead)) {
            pos = pos.add(stride);
        } else if (alive && free(pos.add(0.0, 0.3, 0.0), new Vec3(0.0, 1.0, 0.0)) && free(pos.add(0.0, 1.3, 0.0), ahead)) {
            pos = pos.add(stride).add(0.0, 1.0, 0.0);
        } else if (alive) {
            stride = stride.scale(-1.0);
        }
        BlockHitResult ground = level.clip(new ClipContext(pos.add(0.0, 0.3, 0.0), pos.add(0.0, -0.4, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (ground.getType() == HitResult.Type.MISS) {
            running = false;
            vel = stride;
        } else {
            pos = ground.getLocation().add(0.0, 0.1, 0.0);
        }
        trail(from, pos);
        if (age % 2 == 0) {
            lie();
        }
    }

    private boolean free(Vec3 from, Vec3 way) {
        return level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /** Puts up blocks that go away by themselves, wherever there is air and nobody stands. */
    private void build(Entity caster, Vec3 at) {
        boolean wall = params.effect() == BoltParams.Effect.WALL;
        if (!wall && params.effect() != BoltParams.Effect.PLATFORM) {
            return;
        }
        // Along the axis nearest to the way it was cast, so that the wall has no gaps.
        boolean alongX = Math.abs(heading.x) > Math.abs(heading.z);
        BlockPos centre = BlockPos.containing(at);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= (wall ? 2 : 1); b++) {
                BlockPos bp = !wall ? centre.offset(a, 0, b) : alongX ? centre.offset(0, b, a) : centre.offset(a, b, 0);
                BlockState there = level.getBlockState(bp);
                if (there.isAir() && level.isLoaded(bp) && level.mayInteract(caster, bp)
                        && level.getEntitiesOfClass(LivingEntity.class, new AABB(bp), Entity::isAlive).isEmpty()) {
                    level.setBlockAndUpdate(bp, PassingBlock.BLOCK.defaultBlockState());
                }
            }
        }
    }

    private boolean supported() {
        return level.clip(new ClipContext(pos, pos.add(0.0, -0.3, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() != HitResult.Type.MISS;
    }

    /** Something that lies in wait looks round for a visitor, its caster included, once it has lain there a while. */
    private void watch() {
        Area area = params.area();
        if (area.kind() != Area.Kind.TRIP || age < ARMING || age % area.every() != 0) {
            return;
        }
        AABB around = AABB.ofSize(pos, area.radius() * 2, area.radius() * 2, area.radius() * 2);
        if (!level.getEntitiesOfClass(LivingEntity.class, around, e -> e.isAlive() && !e.isSpectator()
                && !(e instanceof ArmorStand) && e.getBoundingBox().distanceToSqr(pos) <= area.radius() * area.radius())
                .isEmpty()) {
            setOff(2);
        }
    }

    /** A blast within {@code radius} of {@code at}, or this caster's own call, reaches something that waits for it. */
    void setOff(ServerLevel where, Vec3 at, double radius, UUID onlyOf) {
        if (where == level && params.area().waits() && pos.distanceToSqr(at) <= radius * radius
                && (onlyOf == null || onlyOf.equals(casterId))) {
            setOff(2 + ThreadLocalRandom.current().nextInt(4)); // one after another, not all in the same tick
        }
    }

    private void setOff(int fuse) {
        if (!setOff) {
            setOff = true;
            ticksLeft = endless ? fuse : Math.min(ticksLeft, fuse);
            endless = false;
        }
    }

    private void bounce(BlockHitResult hit) {
        Direction face = hit.getDirection();
        Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        vel = BoltMotion.bounce(vel, n);
        pos = hit.getLocation().add(n.scale(0.05));
        bouncesLeft--;
        if (vel.lengthSqr() > 0.04) {
            level.sendParticles(look.trail(), McUtil.x(pos), McUtil.y(pos), McUtil.z(pos),
                    3, 0.05, 0.05, 0.05, 0.02);
        }
    }

    boolean isNear(Level where, Vec3 at, double range) {
        return where == level && pos.distanceToSqr(at) <= range * range;
    }

    boolean castBy(Entity who) {
        return castBy(who.getUUID());
    }

    private boolean castBy(UUID who) {
        return casterId.equals(who);
    }

    /** Kicked away: only bombs and the like are solid enough. A burning fuse keeps burning. */
    boolean kick(ServerLevel where, Vec3 foot, double radius, Vec3 velocity) {
        if (!isBombIn(where) || pos.distanceToSqr(foot) > radius * radius) {
            return false;
        }
        vel = velocity;
        resting = false;
        running = false;
        return true;
    }

    boolean isBombIn(ServerLevel where) {
        return where == level && params.flight().rests();
    }

    @Override
    public Vec3 pos() {
        return pos;
    }

    @Override
    public Vec3 velocity() {
        return vel;
    }

    @Override
    public double damage() {
        return damage;
    }

    @Override
    public void redirect(Vec3 to, Vec3 velocity) {
        pos = to;
        vel = velocity;
    }

    @Override
    public void stop() {
        stopped = true;
    }

    /** Whether something can still change its way: it flies, and it is there to be touched. */
    boolean isLoose(ServerLevel where, Vec3 at, double radius) {
        return where == level && !stopped && !resting && !params.flight().ghost() && !params.flight().instant()
                && pos.distanceToSqr(at) <= radius * radius;
    }

    Vec3 vel() {
        return vel;
    }

    /** Where it is going, or was aimed if it stands still; length 1. */
    Vec3 way() {
        return vel.lengthSqr() > 1.0e-8 ? vel.normalize() : heading.normalize();
    }

    BoltParams params() {
        return params;
    }

    BoltExtras extras() {
        return extras;
    }

    Entity caster() {
        return level.getEntity(casterId);
    }

    /** Whether it is over: it hit something, ran out or was taken away. */
    boolean stopped() {
        return stopped;
    }

    void tie(Anchor to) {
        anchor = to;
    }

    /** Never touches this creature, nor does its blast. */
    void spare(Entity e) {
        alreadyHit.put(e.getUUID(), Integer.MAX_VALUE);
    }

    private boolean isSpared(Entity e) {
        return Integer.valueOf(Integer.MAX_VALUE).equals(alreadyHit.get(e.getUUID()));
    }

    /** To the middle of the nearest creature it could hit within {@code range}, if there is one. */
    void jump(Entity caster, double range) {
        if (params.flight().ghost() || params.flight().rests()) {
            return;
        }
        Vec3 there = null;
        for (Entity e : level.getEntities(caster, AABB.ofSize(pos, range * 2, range * 2, range * 2), this::canHit)) {
            Vec3 centre = e.getBoundingBox().getCenter();
            if (centre.distanceTo(pos) <= range && (there == null || centre.distanceTo(pos) < there.distanceTo(pos))) {
                there = centre;
            }
        }
        if (there != null) {
            level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 8, 0.1, 0.1, 0.1, 0.2);
            pos = there;
        }
    }

    /** Another bolt of the same caster, without a trigger. Null if there are too many. */
    Bolt launch(BoltParams p, Vec3 at, Vec3 velocity, Mods m, List<Bolt> out) {
        if (!CastManager.hasRoom(out.size())) {
            return null;
        }
        Bolt bolt = new Bolt(level, casterId, at, velocity, BoltMotion.lifetime(p, m), m.harmless() ? 0.0 : p.damage(),
                p, TriggerKind.NONE, List.of(), m);
        out.add(bolt);
        return bolt;
    }

    ServerLevel level() {
        return level;
    }

    boolean isPartner(Bolt of, Extra kind, double range) {
        return !stopped && castBy(of.casterId) && mods.extras().contains(kind) && isNear(of.level, of.pos, range);
    }

    /** Whether it can hurt this creature, hit already or not. */
    boolean isFoe(LivingEntity e) {
        return e.isAlive() && !e.isSpectator() && !CastManager.spares(caster(), e);
    }

    /** Cuts away the ground around it. */
    void eat(Entity caster, double radius) {
        dig(caster, pos, radius, false);
        dig(caster, pos.add(vel), radius, false);
    }

    private boolean isElectric() {
        return params.particle().equals("storm") || params.particle().equals("spark") && params == BoltExtras.ZAP;
    }

    /** Becomes another bolt of the same caster on the same way, without its blast or payload. */
    boolean become(BoltParams what, Bolt by, double range, List<Bolt> out) {
        if (this == by || stopped || params == what || params.area().kind() == Area.Kind.TURN
                || !isNear(by.level, by.pos, range)) {
            return false;
        }
        stopped = true;
        Bolt now = launch(what, pos, vel, Mods.NONE, out);
        if (now != null) {
            now.heading = heading;
        }
        return true;
    }

    /** Another mod's shot becomes a bolt on the same way. It stays its shooter's, so it can hurt you. */
    boolean replace(OtherShots.Shot shot, BoltParams what, List<Bolt> out) {
        if (!CastManager.hasRoom(out.size())) {
            return false;
        }
        Entity from = shot.shooter();
        out.add(new Bolt(level, from == null ? UUID.randomUUID() : from.getUUID(), shot.pos(), shot.velocity(),
                BoltMotion.lifetime(what, Mods.NONE), what.damage(), what, TriggerKind.NONE, List.of(), Mods.NONE));
        shot.stop();
        return true;
    }

    void strengthen(double by) {
        if (!mods.harmless()) {
            damage += by;
        }
    }

    /** Taken in by another bolt: gone, without a payload. Returns the damage it would have done, or 0 if it can't be. */
    double devouredBy(Bolt other, double range) {
        if (other == this || !castBy(other.casterId) || stopped || !isNear(other.level, other.pos, range)
                || mods.extras().contains(Extra.DEVOUR)) {
            return 0.0;
        }
        stopped = true;
        level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z, 8, 0.1, 0.1, 0.1, 0.1);
        return damage;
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
        if (!(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator()) {
            return false;
        }
        Integer hitAt = alreadyHit.get(e.getUUID());
        if (hitAt != null && !params.area().barrier() && (params.flight().rehit() == 0 || age - hitAt < params.flight().rehit())) {
            return false;
        }
        // A kind effect is for anyone; otherwise some are spared, but never its own caster (hitsCaster).
        return !CastManager.spares(level.getEntity(casterId), e) || params.effect() == BoltParams.Effect.HEAL || params.effect() == BoltParams.Effect.SWAP;
    }

    private void hurt(Entity caster, Entity target, Vec3 at) {
        if (!(target instanceof LivingEntity living) || damage <= 0.0) {
            return;
        }
        double dmg = damage + CHARGE_HURTS * mods.charge() * Curses.more(living, Curse.SPARKS);
        if (critChance > 0 && ThreadLocalRandom.current().nextDouble() < critChance
                || mods.critOn().stream().anyMatch(c -> Conditions.on(living, c))) {
            dmg *= CRIT_MULT;
            level.sendParticles(ParticleTypes.CRIT, McUtil.x(at), McUtil.y(at), McUtil.z(at), 24, 0.3, 0.3, 0.3, 0.4);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, McUtil.x(at), McUtil.y(at), McUtil.z(at), 12, 0.3, 0.3,
                    0.3, 0.3);
        }
        // Checked against the 26.3 jar: DamageSources.indirectMagic, hurtServer, igniteForSeconds(float).
        DamageSource source = new BoltHit(level.damageSources().indirectMagic(caster, caster), at, isElectric());
        dmg *= Curses.more(living, isElectric() ? Curse.SPARKS : Curse.BOLTS);
        SpellDamage.hit(level, living, source, (float) dmg);
        if (knockback > 0) {
            // On top of the push every hit gives, along the bolt's path. It respects knockback resistance.
            Vec3 way = vel.normalize();
            living.knockback(knockback, -way.x, -way.z, source, (float) dmg);
        }
        if (params.igniteSeconds() > 0) {
            living.igniteForSeconds(params.igniteSeconds());
        }
    }

    /** Lightning leaps from what a charged bolt hits to those nearest to it. */
    private void shock(Entity caster, LivingEntity from) {
        if (mods.charge() <= 0 || mods.harmless()) {
            return;
        }
        Vec3 at = from.getBoundingBox().getCenter();
        Areas.inside(level, at, CHARGE_LEAPS).stream()
                .filter(e -> e != from && e != caster && !CastManager.spares(caster, e))
                .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(from))).limit(mods.charge()).forEach(e -> {
                    SparkArcPayload.send(level, at, e.getBoundingBox().getCenter(), false);
                    SpellDamage.hit(level, e, level.damageSources().indirectMagic(caster, caster),
                            (float) (2.0 * CHARGE_HURTS * Curses.more(e, Curse.SPARKS)));
                });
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
    private void explode(Entity caster, Vec3 at, List<Bolt> spawned) {
        ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion e, Entity entity) {
                return !CastManager.blastSpares(caster, entity) && !isSpared(entity) && super.shouldDamageEntity(e, entity);
            }

            @Override
            public float getEntityDamageAmount(Explosion e, Entity entity, float exposure) {
                SpellDamage.unprotect(entity);
                double more = entity instanceof LivingEntity living ? Curses.more(living, Curse.BLASTS) : 1.0;
                return (float) (super.getEntityDamageAmount(e, entity, exposure) * blastMult * more);
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                // Thrown up, one it spares would be hurt by the fall.
                return isSpared(entity) ? 0.0f : super.getKnockbackMultiplier(entity);
            }
        };
        DamageSource source = SpellDamage.blast(level, caster);
        Entity from = !params.blastHurtsCaster() ? caster : new PrimedTnt(level, McUtil.x(at), McUtil.y(at),
                McUtil.z(at), caster instanceof LivingEntity living ? living : null);
        level.explode(from, source, rules, McUtil.x(at), McUtil.y(at), McUtil.z(at), (float) explosion, false,
                Level.ExplosionInteraction.TNT);
        CastManager.setOff(level, at, explosion * 1.3, null);
        if (params.effect() == BoltParams.Effect.FREEZE) {
            double reach = explosion + 1.0;
            for (Entity e : level.getEntities(caster, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), this::canHit)) {
                Areas.chill((LivingEntity) e, caster, (int) params.effectPower());
            }
        }
        if (params.shards() != null) {
            scatter(at, spawned);
        }
    }

    /** Whether its shards fly out as it ends. A field sends them out all along. */
    private boolean scatters() {
        return params.shards() != null && !params.area().sends();
    }

    /** Flies apart. Half of the pieces go upward, so that a burst on the ground doesn't bury itself. */
    private void scatter(Vec3 at, List<Bolt> spawned) {
        for (int i = 0; i < params.shards().count(); i++) {
            shard(at, withSpread(new Vec3(0.0, 1.0, 0.0), i % 2 == 0 ? 180.0 : 300.0), spawned);
        }
    }

    /** Sends its shards out evenly round, from where it was aimed; each turn a little further round, if it turns. */
    private void emit(List<Bolt> spawned) {
        int n = params.shards().count();
        for (int i = 0; i < n; i++) {
            double turn = Math.toRadians(params.area().power() * age / params.area().every() + 360.0 * i / n);
            Vec3 way = heading.normalize();
            way = new Vec3(way.x * Math.cos(turn) - way.z * Math.sin(turn), params.area().power() == 0.0 ? way.y : 0.0,
                    way.x * Math.sin(turn) + way.z * Math.cos(turn));
            shard(pos, way.lengthSqr() < 1.0e-6 ? new Vec3(Math.cos(turn), 0.0, Math.sin(turn)) : way.normalize(), spawned);
        }
    }

    private Vec3 randomSpot(double radius) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return pos.add(r.nextDouble(-radius, radius), r.nextDouble(-radius, radius), r.nextDouble(-radius, radius));
    }

    private void barrage(Entity caster, List<Bolt> spawned) {
        double radius = params.area().radius();
        Vec3 at = randomSpot(radius);
        if (ThreadLocalRandom.current().nextInt(5) == 0) {
            at = Areas.inside(level, pos, radius).stream().filter(e -> e != caster && canHit(e)).findAny()
                    .map(e -> e.getBoundingBox().getCenter()).orElse(at);
        }
        shard(at, Vec3.ZERO, spawned);
    }

    /** From as high as there is room above a random spot. */
    private void rain(Entity caster, List<Bolt> spawned) {
        Vec3 spot = randomSpot(params.area().radius());
        spot = new Vec3(spot.x, pos.y, spot.z);
        BlockHitResult roof = level.clip(new ClipContext(spot, spot.add(0.0, params.area().power(), 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 from = roof.getLocation().subtract(0.0, 0.3, 0.0);
        if (params.area().radius() <= DRAWN_RADIUS) {
            level.sendParticles(look.trail(), from.x, from.y, from.z, 10, 1.2, 0.2, 1.2, 0.01); // the cloud itself
        }
        shard(from, new Vec3(0.0, -1.0, 0.0), spawned);
    }

    private void shard(Vec3 at, Vec3 way, List<Bolt> spawned) {
        if (CastManager.hasRoom(spawned.size())) {
            BoltParams p = params.shards().bolt();
            int wider = params.area().kind() == Area.Kind.EMIT ? mods.beams() : 0;
            if (wider > 0) {
                BoltParams ray = p;
                p = new BoltParams(p.speed(), p.lifetimeTicks() + wider * 2, p.damage() + wider, p.gravity(),
                        p.igniteSeconds(), p.particle()).effect(p.effect(), p.effectPower())
                        .flight(f -> ray.flight().size(ray.flight().size() + 0.25 * wider));
            }
            spawned.add(new Bolt(level, casterId, at.add(way.scale(0.2)), way.scale(p.speed()), p.lifetimeTicks(),
                    mods.harmless() ? 0.0 : p.damage() * mods.damageMult(), p, TriggerKind.NONE, List.of(), Mods.NONE));
        }
    }

    /** What it does to a creature besides hurting it. */
    private void touch(Entity caster, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        switch (params.effect()) {
            case FREEZE -> Areas.chill(living, caster, (int) params.effectPower());
            case HEAL -> {
                living.heal((float) params.effectPower());
                Vec3 c = living.getBoundingBox().getCenter();
                level.sendParticles(ParticleTypes.HEART, c.x, c.y + 0.6, c.z, 4, 0.3, 0.3, 0.3, 0.0);
            }
            case SWAP -> {
                Vec3 here = caster.position();
                Vec3 there = living.position();
                move(living, here);
                move(caster, there);
            }
            case FETCH -> move(living, caster.position().add(caster.getLookAngle().multiply(1.0, 0.0, 1.0)));
            default -> {
                // nothing more
            }
        }
    }

    /** On to the nearest creature it hasn't hit yet and can see from this one. False if there is none. */
    private boolean leap(Entity caster, Entity from) {
        Vec3 here = from.getBoundingBox().getCenter();
        double range = params.effectPower();
        Vec3 next = null;
        for (Entity e : level.getEntities(caster, AABB.ofSize(here, range * 2, range * 2, range * 2), this::canHit)) {
            Vec3 there = e.getBoundingBox().getCenter();
            double dist = there.distanceTo(here);
            if (dist <= range && (next == null || dist < next.distanceTo(here)) && level.clip(new ClipContext(here, there,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)).getType() == HitResult.Type.MISS) {
                next = there;
            }
        }
        if (next == null) {
            return false;
        }
        pos = here;
        vel = next.subtract(here).normalize().scale(Math.max(vel.length(), 0.5));
        return true;
    }

    void gather(ServerLevel where, Vec3 at, double radius) {
        if (where == level && !params.flight().ghost() && pos.distanceToSqr(at) <= radius * radius) {
            pos = at;
            resting = false;
        }
    }

    /** Bent by a pull or a push nearby. */
    void drag(ServerLevel where, Vec3 at, double radius, double strength) {
        if (where == level && !resting && !params.flight().ghost()) {
            vel = vel.add(Areas.pull(at, pos, radius, strength));
        }
    }

    /** Breaks soft blocks within {@code r} (not block entities, not past deepslate, not where not allowed). */
    void dig(Entity caster, Vec3 at, double r, boolean drops) {
        int span = (int) Math.ceil(r);
        BlockPos centre = BlockPos.containing(at);
        int broken = 0;
        int most = r >= GIANT ? DIG_MAX_GIANT : DIG_MAX;
        for (int dx = -span; dx <= span && broken < most; dx++) {
            for (int dy = -span; dy <= span && broken < most; dy++) {
                for (int dz = -span; dz <= span && broken < most; dz++) {
                    BlockPos bp = centre.offset(dx, dy, dz);
                    if (Vec3.atCenterOf(bp).distanceTo(at) > r + 0.5) {
                        continue;
                    }
                    BlockState state = level.getBlockState(bp);
                    float hard = state.getDestroySpeed(level, bp);
                    boolean tooHard = hard > DIG_HARDNESS
                            && !(params.effect() == BoltParams.Effect.DIG_HARD && state.is(HARD_ROCK));
                    if (state.isAir() || state.hasBlockEntity() || hard < 0 || tooHard || !level.mayInteract(caster, bp)) {
                        continue;
                    }
                    if (level.destroyBlock(bp, drops, caster)) {
                        broken++;
                    }
                }
            }
        }
    }

    /** Soft ground within reach comes loose, lowest first, as falling blocks. */
    void crumble(Entity caster, Vec3 at, double r) {
        int span = (int) Math.ceil(r);
        BlockPos centre = BlockPos.containing(at);
        int loosened = 0;
        for (int dy = -span; dy <= span; dy++) {
            for (int dx = -span; dx <= span; dx++) {
                for (int dz = -span; dz <= span && loosened < CRUMBLE_MAX; dz++) {
                    BlockPos bp = centre.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(bp);
                    float hard = state.getDestroySpeed(level, bp);
                    if (Vec3.atCenterOf(bp).distanceTo(at) <= r && !state.isAir() && !state.hasBlockEntity() && hard >= 0
                            && hard <= DIG_HARDNESS && state.getFluidState().isEmpty() && level.mayInteract(caster, bp)
                            && FallingBlock.isFree(level.getBlockState(bp.below()))) {
                        FallingBlockEntity.fall(level, bp, state);
                        loosened++;
                    }
                }
            }
        }
    }

    /** What the end of the bolt does to its caster: a teleport to there, or a pull toward it. */
    private void moveCaster(Entity caster, Vec3 at) {
        if (params.effect() == BoltParams.Effect.TELEPORT) {
            teleport(caster, at);
        } else if (params.effect() == BoltParams.Effect.GRAPPLE) {
            Vec3 way = at.subtract(caster.getBoundingBox().getCenter());
            caster.setDeltaMovement(way.normalize().scale(Math.min(params.effectPower(), way.length() * 0.4)));
            caster.syncVelocity = true;
            caster.resetFallDistance();
        }
    }

    /** Moves the caster to where the bolt landed, feet just below the point. */
    private void teleport(Entity caster, Vec3 at) {
        if (caster.level() != level) {
            return;
        }
        Vec3 dest = at.subtract(0.0, 0.5, 0.0);
        if (!level.getBlockState(BlockPos.containing(dest)).getCollisionShape(level, BlockPos.containing(dest))
                .isEmpty()) {
            dest = at; // landed on a floor: stand on it
        }
        move(caster, dest);
    }

    /** Teleports an entity, facing as it did, with a sound at both ends. */
    private void move(Entity who, Vec3 dest) {
        Vec3 from = who.position();
        who.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), who.getYRot(), who.getXRot(), true);
        who.resetFallDistance();
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.2f);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.2f);
        level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1.0, from.z, 30, 0.3, 0.6, 0.3, 0.4);
    }

    /** The ground opens, and one more worm comes down. */
    private void worms(Entity caster) {
        if (age == params.area().every()) {
            HugeBlasts.open(level, caster, pos, PIT);
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double wide = params.area().radius();
        double high = params.area().power();
        Vec3 from = pos.add(r.nextDouble(-wide, wide), r.nextDouble(high * 0.55, high), r.nextDouble(-wide, wide));
        if (level.isLoaded(BlockPos.containing(from))) {
            Thralls.call(level, from, Thralls.Who.GREAT_WORM);
        }
    }

    /** The effects that reach far beyond the bolt. */
    private void great(Entity caster, Vec3 at) {
        switch (params.effect()) {
            case HUGE_BLAST -> HugeBlasts.start(level, caster, at, params.effectPower(),
                    mods.harmless() ? 0.0 : mods.damageMult() * mods.blastDamage());
            case HATCH -> Thralls.call(level, at, Thralls.Who.HATCHLING);
            case COBBLING -> Thralls.call(level, at, Thralls.Who.COBBLING);
            case WRAITH -> Thralls.call(level, at, Thralls.Who.WRAITH);
            case SHEEP -> Areas.inside(level, at, params.effectPower()).forEach(
                    e -> Thralls.change(e, Thralls.Shape.SHEEP, CHANGED));
            case ERASE -> {
                for (LivingEntity e : Areas.inside(level, at, params.effectPower())) {
                    if (e != caster && !(e instanceof Player) && canHit(e) && !e.is(ConventionalEntityTypeTags.BOSSES)) {
                        Vec3 c = e.getBoundingBox().getCenter();
                        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.3, 0.3, 0.3, 0.0);
                        e.hurtServer(level, SpellDamage.blast(level, caster), Float.MAX_VALUE);
                    }
                }
                if (caster instanceof LivingEntity living) {
                    float price = Math.max(living.getHealth() * 0.075F, ERASE_PRICE);
                    living.setHealth(Math.max(1.0F, living.getHealth() - price));
                }
            }
            default -> {
                // nothing far-reaching
            }
        }
    }

    /** Stops what comes in from outside; a ring lets its caster's own bolts by, and singes whoever it brushes. */
    private void guard(Entity caster) {
        boolean ring = params.area().kind() == Area.Kind.RING;
        if (ring) {
            pos = caster.getBoundingBox().getCenter();
        }
        guard.tick();
        for (OtherShots.Shot shot : CastManager.shots(level, this, pos,
                params.area().radius() + guard.radius() + SHOT_SPEED)) {
            Vec3 p = shot.pos().subtract(pos);
            Vec3 v = shot.velocity();
            if (!(ring && shot.by(casterId)) && guard.stops(p.x, p.y, p.z, v.x, v.y, v.z, shot.damage())) {
                shot.stop();
                impact(shot.pos());
            }
        }
        if (ring && age % RING_REST == 0 && !mods.harmless()) {
            for (int i = 0; i < guard.parts(); i++) {
                for (LivingEntity e : Areas.inside(level, pos.add(guard.x(i), 0.0, guard.z(i)), guard.radius())) {
                    if (e != caster && canHit(e)) {
                        e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), RING_DAMAGE);
                    }
                }
            }
        }
    }

    /** Three times in four, and three in four of those at somebody; otherwise anywhere. */
    private void lash(Entity caster, List<Bolt> spawned) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (r.nextInt(4) == 0) {
            return;
        }
        Vec3 way = withSpread(new Vec3(0.0, 1.0, 0.0), 360.0);
        List<LivingEntity> foes = r.nextInt(4) == 0 ? List.of() : Areas.inside(level, pos, params.area().radius()).stream()
                .filter(e -> e != caster && !(e instanceof ArmorStand) && canHit(e)).toList();
        if (!foes.isEmpty()) {
            Vec3 to = foes.get(r.nextInt(foes.size())).getBoundingBox().getCenter().subtract(pos);
            way = to.lengthSqr() < 1.0e-6 ? way : to.normalize();
        }
        shard(pos, way, spawned);
    }

    private void buzz(Entity caster) {
        Entity goal = caster;
        double reach = params.effectPower();
        if (reach > 0) {
            double best = Double.MAX_VALUE;
            for (LivingEntity e : Areas.inside(level, caster.position(), reach)) {
                double d = e.distanceToSqr(caster);
                if (e != caster && d < best && !(e instanceof ArmorStand) && e.isAlive()
                        && !CastManager.spares(caster, e)) {
                    best = d;
                    goal = e;
                }
            }
        }
        Vec3 to = goal.getBoundingBox().getCenter().subtract(pos);
        Vec3 jitter = withSpread(new Vec3(0.0, 1.0, 0.0), 360.0).scale(SWARM_JITTER);
        vel = vel.scale(SWARM_DRAG).add(to.lengthSqr() < 1.0e-6 ? Vec3.ZERO : to.normalize().scale(SWARM_PULL)).add(jitter);
    }

    private void strike(List<Bolt> spawned) {
        for (OtherShots.Shot shot : CastManager.shots(level, this, pos, params.area().radius())) {
            Vec3 way = shot.pos().subtract(pos);
            shot.stop();
            shard(shot.pos(), way.lengthSqr() < 1.0e-6 ? new Vec3(0.0, 1.0, 0.0) : way.normalize(), spawned);
        }
    }

    /** This bolt as something that shields and the like can stop, or null: areas, bombs and lightning can't be. */
    OtherShots.Shot asShot() {
        if (gone || resting || params.flight().ghost() || params.flight().rests() || params.flight().instant()
                || vel.lengthSqr() < 1.0e-6) {
            return null;
        }
        return new OtherShots.Shot() {
            @Override
            public Vec3 pos() {
                return pos;
            }

            @Override
            public Vec3 velocity() {
                return vel;
            }

            @Override
            public double damage() {
                return damage;
            }

            @Override
            public boolean by(UUID shooter) {
                return casterId.equals(shooter);
            }

            @Override
            public Entity shooter() {
                return caster();
            }

            @Override
            public boolean isFriendOf(Entity who) {
                return casterId.equals(who.getUUID()) || caster() instanceof Player && who instanceof Player
                        || CastManager.spares(caster(), who);
            }

            @Override
            public void send(Vec3 velocity) {
                vel = velocity;
            }

            @Override
            public void stop() {
                gone = true;
            }
        };
    }

    boolean isIn(ServerLevel where) {
        return where == level && !gone;
    }


    private void leaveMatter(Entity caster, Vec3 at) {
        if (params.matter() != null) {
            Matters.end(level, caster, at, params.matter(), held);
        }
    }

    /** Where a cloud hangs: some way above, or under the ceiling. */
    private Vec3 overhead() {
        BlockHitResult up = level.clip(new ClipContext(pos, pos.add(0.0, OVERHEAD, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        return up.getType() == HitResult.Type.MISS ? up.getLocation() : up.getLocation().add(0.0, -0.3, 0.0);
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
        Vec3 dir = vel.lengthSqr() > 1.0e-8 ? vel.normalize() : heading.normalize();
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
        ModSounds.playCast(level, at, key, 0.8f); // the payload's own cast sound
    }

    private void trail(Vec3 from, Vec3 to) {
        Tint tint = mods.tint();
        if (tint == Tint.INVISIBLE || params.effect() == BoltParams.Effect.VANISH) {
            return;
        }
        if (tint == null && McUtil.lightning(params.particle())) {
            // Drawn by each client as a small lightning streak (client/SparkArcs): one packet, no particles.
            SparkArcPayload.send(level, from, to, false);
            return;
        }
        ParticleOptions particle = tint == null ? look.trail() : BoltLook.coloured(tint.rgb(age));
        shell(to, params.flight().size() + params.flight().growth() * age, 8);
        ParticleOptions accent = tint == null ? look.accent() : null;
        Vec3 seg = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(seg.length() / look.spacing()));
        // From 1: the start point was this bolt's end point last tick, already drawn.
        for (int i = 1; i <= steps; i++) {
            Vec3 pt = from.add(seg.scale(i / (double) steps));
            level.sendParticles(particle, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.02, 0.02, 0.02, 0.0);
            if (accent != null && i % 2 == 0) {
                level.sendParticles(accent, McUtil.x(pt), McUtil.y(pt), McUtil.z(pt), 1, 0.08, 0.08, 0.08, 0.06);
            }
        }
    }

    /** A thing at rest: a small upright heap of its light, so that it can be seen on the ground. */
    private void lie() {
        for (int i = 0; i < 4; i++) {
            level.sendParticles(look.trail(), pos.x, pos.y + 0.05 + i * 0.13, pos.z, 1, 0.05 * (3 - i), 0.02, 0.05 * (3 - i),
                    0.0);
        }
        if (look.accent() != null && age % (REST_CHECK * 3) == 0) {
            level.sendParticles(look.accent(), pos.x, pos.y + 0.5, pos.z, 2, 0.15, 0.1, 0.15, 0.01);
        }
    }

    /** Shows how wide a wide bolt is: dots on a sphere round it. */
    private void shell(Vec3 at, double radius, int dots) {
        if (radius < 0.5 || mods.tint() == Tint.INVISIBLE) {
            return;
        }
        for (int i = 0; i < dots; i++) {
            Vec3 p = at.add(withSpread(new Vec3(0.0, 1.0, 0.0), 360.0).scale(radius));
            level.sendParticles(mods.tint() == null ? look.trail() : BoltLook.coloured(mods.tint().rgb(age + i)),
                    p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The level direction a barrier faces: the way it was cast. */
    private Vec3 facing() {
        Vec3 level = new Vec3(heading.x, 0.0, heading.z);
        return level.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : level.normalize();
    }

    /** Hurts whoever touches the barrier, but not its caster, and no one again before {@link #BARRIER_REST} ticks. */
    private void barrier(Entity caster) {
        Area area = params.area();
        double dmg = mods.harmless() ? 0.0 : area.power() * mods.damageMult();
        if (dmg <= 0.0) {
            return;
        }
        Vec3 n = facing();
        double reach = area.radius() * 1.5 + 1.0; // a wall cast at an angle reaches into the corners
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(pos, reach * 2, reach * 2, reach * 2),
                e -> e != caster && !(e instanceof ArmorStand) && canHit(e))) {
            Integer hitAt = alreadyHit.get(e.getUUID());
            AABB box = e.getBoundingBox();
            Vec3 c = box.getCenter().subtract(pos);
            if ((hitAt == null || age - hitAt >= BARRIER_REST) && area.touches(c.x, c.y, c.z, box.getXsize() / 2,
                    box.getYsize() / 2, box.getZsize() / 2, n.x, n.z)) {
                alreadyHit.put(e.getUUID(), age);
                e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), (float) dmg);
                impact(box.getCenter());
            }
        }
    }

    /** Dots of light all over a barrier, most of them on its edges. */
    private void sheet() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double size = params.area().radius();
        Vec3 n = facing();
        Vec3 side = new Vec3(-n.z, 0.0, n.x);
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        for (int i = 0; i < (params.area().kind() == Area.Kind.CAGE ? CAGE_DOTS : BARRIER_DOTS); i++) {
            double a = r.nextDouble(-size, size);
            double b = i % 3 == 0 ? r.nextDouble(-size, size) : r.nextBoolean() ? size : -size;
            if (r.nextBoolean()) {
                double swap = a;
                a = b;
                b = swap;
            }
            Vec3 p = switch (params.area().kind()) {
                case FLOOR -> new Vec3(a, 0.0, b);
                case WALL -> side.scale(a).add(up.scale(b));
                default -> {
                    double face = r.nextBoolean() ? size : -size;
                    int axis = r.nextInt(3);
                    yield axis == 0 ? new Vec3(face, a, b) : axis == 1 ? new Vec3(a, face, b) : new Vec3(a, b, face);
                }
            };
            level.sendParticles(look.trail(), pos.x + p.x, pos.y + p.y, pos.z + p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void impact(Vec3 at) {
        ModSounds.play(level, at, ModSounds.impact(params.particle()), 0.9f);
        if (McUtil.lightning(params.particle())) {
            SparkArcPayload.send(level, at, at, true);
            return;
        }
        level.sendParticles(look.trail(), McUtil.x(at), McUtil.y(at), McUtil.z(at), look.burst(), 0.2, 0.2, 0.2, 0.06);
        ParticleOptions accent = look.accent();
        if (accent != null) {
            level.sendParticles(accent, McUtil.x(at), McUtil.y(at), McUtil.z(at), 8, 0.25, 0.25, 0.25, 0.15);
        }
    }
}
