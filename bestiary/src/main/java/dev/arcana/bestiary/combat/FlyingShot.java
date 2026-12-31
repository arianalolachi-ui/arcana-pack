package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.engine.DamageType;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyShot.Velocity;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;

/**
 * One enemy shot in the air. Like a staff's bolt it is simulated on the server and is not an entity; the rules of each
 * kind are in {@link EnemyShot}. It costs one block ray and one entity search a tick.
 */
final class FlyingShot implements AirShot {

    /** How much wider than itself a body is for a shot, in blocks. */
    private static final double HIT_MARGIN = 0.15;
    /** How far off a surface a bounced shot starts again. */
    private static final double SURFACE_GAP = 0.12;

    final int id;
    final ServerLevel level;
    final EnemyShot kind;
    private final Entity shooter;
    private final Herd herd;
    private Vec3 pos;
    private Vec3 vel;
    private int age;
    private int bouncesLeft;
    private final double factor;
    private boolean stopped;

    FlyingShot(int id, ServerLevel level, EnemyShot kind, Entity shooter, Herd herd, Vec3 pos, Vec3 vel,
               double factor) {
        this.id = id;
        this.level = level;
        this.kind = kind;
        this.shooter = shooter;
        this.herd = herd;
        this.pos = pos;
        this.vel = vel;
        this.bouncesLeft = kind.flight().bounces();
        this.factor = factor;
    }

    @Override
    public EnemyShot kind() {
        return kind;
    }

    @Override
    public Entity shooter() {
        return shooter;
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
    public void redirect(Vec3 to, Vec3 velocity) {
        pos = to;
        vel = velocity;
    }

    @Override
    public void stop() {
        stopped = true;
    }

    boolean isStopped() {
        return stopped;
    }

    /** Advances one tick. Returns true when it is over. */
    boolean tick() {
        if (stopped) {
            return true;
        }
        // The first tick only shows it where it left the shooter.
        if (age++ == 0) {
            return false;
        }
        if (kind.turnDeg() > 0.0 && shooter instanceof Mob mob && mob.getTarget() != null) {
            steer(mob.getTarget().getBoundingBox().getCenter());
        }
        if (kind.speedsUpTo() > 0.0 && vel.length() < kind.speedsUpTo()) {
            vel = vel.scale(1.06);
        }
        Vec3 from = pos;
        Vec3 to = pos.add(vel);
        // Fire ends in water; the rest flies through it.
        boolean burstsInWater = kind.hit().type() == DamageType.FIRE;
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                burstsInWater ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, shooter));
        boolean hitBlock = !kind.ghostly() && block.getType() != HitResult.Type.MISS;
        Vec3 end = hitBlock ? block.getLocation() : to;

        if (kind.touches()) {
            Struck struck = firstStruck(from, end);
            if (struck != null) {
                if (kind.heals() > 0.0) {
                    mend(struck.target);
                }
                if (kind.hit().damage() > 0.0) {
                    hit(struck.target);
                }
                pos = struck.at;
                finish(struck.target);
                return true;
            }
        }
        if (hitBlock) {
            Vec3 normal = normal(block.getDirection());
            double into = -vel.dot(normal);
            if (!kind.bounces(new Velocity(vel.x, vel.y, vel.z), into, bouncesLeft)) {
                pos = end.add(normal.scale(SURFACE_GAP));
                finish(null);
                return true;
            }
            bounce(end, normal, into);
        } else {
            pos = end;
            vel = vel.add(0.0, -kind.flight().gravity(), 0.0);
        }
        if (age > kind.flight().lifeTicks()) {
            if (kind.blast() != null || kind.splash() != null) {
                finish(null);
            }
            return true;
        }
        return false;
    }

    /** Turns its flight a little towards {@code goal}. */
    private void steer(Vec3 goal) {
        Vec3 want = goal.subtract(pos).normalize();
        Vec3 now = vel.normalize();
        double off = Math.acos(Math.clamp(now.dot(want), -1.0, 1.0));
        double turn = Math.toRadians(kind.turnDeg());
        if (off < 1.0e-3 || off > Math.PI - 1.0e-3) {
            return;
        }
        double share = Math.min(1.0, turn / off);
        // Along the arc between the two directions.
        vel = now.scale(Math.sin((1.0 - share) * off)).add(want.scale(Math.sin(share * off))).normalize().scale(vel.length());
    }

    private record Struck(LivingEntity target, Vec3 at) {
    }

    private Struck firstStruck(Vec3 from, Vec3 end) {
        Struck best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity e : level.getEntities(shooter, new AABB(from, end).inflate(HIT_MARGIN + 0.1), this::canHit)) {
            AABB body = e.getBoundingBox().inflate(HIT_MARGIN);
            Vec3 at = body.contains(from) ? from : body.clip(from, end).orElse(null);
            if (at != null && at.distanceToSqr(from) < bestDistance) {
                bestDistance = at.distanceToSqr(from);
                best = new Struck((LivingEntity) e, at);
            }
        }
        return best;
    }

    /** Shots pass their own herd, as in Noita. */
    private boolean canHit(Entity e) {
        return e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
                && (kind.heals() > 0.0 || herd == null || Shots.herdOf(e) != herd) && !spares(e);
    }

    /** The shot of a player (one they sent back) or of a friend is no danger to either. */
    private boolean spares(Entity e) {
        return Shots.sameSide(shooter, e);
    }

    /** In our points for everyone, so not through heal(), which counts a player's in half-hearts. */
    private void mend(LivingEntity target) {
        double heals = target instanceof ArcanaEnemy enemy ? kind.heals() / enemy.toughness() : kind.heals();
        target.setHealth((float) Math.min(target.getMaxHealth(), target.getHealth() + heals));
        level.sendParticles(ParticleTypes.HEART, target.getX(), target.getY() + target.getBbHeight() + 0.2, target.getZ(),
                2, 0.2, 0.1, 0.2, 0.0);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.6f, 1.5f);
    }

    private void hit(LivingEntity target) {
        if (!target.hurtServer(level, EnemyDamage.hit(level, shooter, kind), (float) (kind.hit().damage() * factor))) {
            return;
        }
        if (kind.rainTicks() > 0) {
            RainClouds.over(target, kind.rainTicks());
        }
        if (kind.burnSeconds() > 0) {
            target.igniteForSeconds(kind.burnSeconds());
        }
        if (kind.chillTicks() > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, kind.chillTicks(), 3), shooter);
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() - 1));
        }
        if (kind.hit().push() > 0.0) {
            Vec3 way = vel.normalize();
            target.knockback(kind.hit().push(), -way.x, -way.z, EnemyDamage.hit(level, shooter, kind),
                    (float) kind.hit().damage());
        }
    }

    private void bounce(Vec3 at, Vec3 normal, double into) {
        Velocity after = kind.bounced(new Velocity(vel.x, vel.y, vel.z), normal.x, normal.y, normal.z);
        vel = new Vec3(after.x(), after.y(), after.z());
        pos = at.add(normal.scale(SURFACE_GAP));
        if (bouncesLeft > 0) {
            bouncesLeft--;
        }
        if (into > 0.15) {
            boolean pellet = kind == EnemyShot.PELLET;
            level.playSound(null, pos.x, pos.y, pos.z, pellet ? SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON
                    : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.HOSTILE, 0.35f, pellet ? 1.8f : 1.4f);
        }
    }

    /** It ran into something, or into {@code struck}. */
    private void finish(LivingEntity struck) {
        if (kind.blast() != null) {
            explode();
        }
        if (kind == EnemyShot.EMBERFALL && struck == null) {
            double way = level.getRandom().nextDouble() * Math.PI * 2;
            for (int side = -1; side <= 1; side += 2) {
                Shots.launch(shooter, EnemyShot.SPOUT, pos.add(0.0, 0.2, 0.0),
                        new Vec3(Math.cos(way) * 0.12 * side, EnemyShot.SPOUT.flight().speed(), Math.sin(way) * 0.12 * side));
            }
        }
        if (kind == EnemyShot.SEEKER) {
            double turn = level.getRandom().nextDouble() * Math.PI;
            for (int i = 0; i < 4; i++) {
                double way = turn + i * Math.PI / 2;
                Shots.launch(shooter, EnemyShot.SPARKLET, pos, new Vec3(Math.cos(way), 0.3, Math.sin(way)).scale(EnemyShot.SPARKLET.flight().speed()));
            }
        }
        if (kind == EnemyShot.WRATH) {
            for (int i = 0; i < 12; i++) {
                double way = i * Math.PI / 6;
                Vec3 out = new Vec3(Math.cos(way), 0.0, Math.sin(way));
                Shots.launch(shooter, EnemyShot.WROTH_SPLINTER, pos.add(out.scale(0.3)), out.scale(EnemyShot.WROTH_SPLINTER.flight().speed()));
            }
        }
        if (kind == EnemyShot.SLAM) {
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0f, 0.9f);
        }
        if (kind == EnemyShot.FROST_BALL) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 50, 0.5, 0.5, 0.5, 0.2);
        }
        if (kind == EnemyShot.STORM_ORB) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 60, 0.8, 0.8, 0.8, 0.9);
        }
        if (kind.splash() != null) {
            Spill.at(level, pos, kind, shooter, struck);
        }
        if (kind.blast() != null || kind.splash() != null) {
            return;
        }
        if (kind == EnemyShot.HEAL || kind == EnemyShot.FLAME) {
            level.sendParticles(kind == EnemyShot.HEAL ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE, pos.x, pos.y, pos.z,
                    3, 0.1, 0.1, 0.1, 0.01);
            return;
        }
        if (kind == EnemyShot.BROOD) {
            Hatchlings.duskwing(level, pos);
            return;
        }
        if (kind == EnemyShot.BOULDER) {
            // The look and sound of a block of stone that breaks.
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, BlockPos.containing(pos), Block.getId(Blocks.STONE.defaultBlockState()));
            return;
        }
        level.sendParticles(kind == EnemyShot.ICE_SHARD ? ParticleTypes.SNOWFLAKE : ParticleTypes.CRIT, pos.x, pos.y, pos.z, 5, 0.05, 0.05, 0.05, 0.15);
    }

    /** Kicked: only what bounces and rolls is an object that can be. Its fuse keeps burning. */
    boolean kick(ServerLevel where, Vec3 foot, double radius, Vec3 velocity) {
        if (where != level || !kind.rolls() || pos.distanceToSqr(foot) > radius * radius) {
            return false;
        }
        vel = velocity;
        return true;
    }

    /** Ends here and now, without having flown. */
    void end() {
        finish(null);
    }

    /**
     * Its explosion. Minecraft finds the blocks and bodies around it, pushes them and draws it; how much it hurts and
     * what it breaks is ours. The mob_griefing rule can keep the blocks whole.
     */
    private void explode() {
        EnemyShot.Blast blast = kind.blast();
        ExplosionDamageCalculator rules = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion e, Entity entity) {
                return blast.damage() > 0.0 && distance(entity) < blast.radius() && !spares(entity);
            }

            @Override
            public float getEntityDamageAmount(Explosion e, Entity entity, float seen) {
                return (float) (kind.blastDamage(distance(entity), seen) * factor);
            }

            @Override
            public Optional<Float> getBlockExplosionResistance(Explosion e, BlockGetter blocks, BlockPos at,
                                                               BlockState state, FluidState fluid) {
                if (state.isAir()) {
                    return fluid.isEmpty() ? Optional.empty() : Optional.of(0.0f);
                }
                float hardness = state.getDestroySpeed(blocks, at);
                return Optional.of(hardness >= 0.0f && hardness <= blast.digs() ? 0.5f : 1.0e6f);
            }
        };
        level.explode(blast.sparesSource() ? shooter : null, EnemyDamage.blast(level, shooter, kind), rules,
                pos.x, pos.y, pos.z, (float) blast.radius(),
                blast.leavesFire() && level.getGameRules().get(GameRules.MOB_GRIEFING), Level.ExplosionInteraction.MOB);
    }

    private double distance(Entity entity) {
        return Math.sqrt(entity.getBoundingBox().distanceToSqr(pos));
    }

    private static Vec3 normal(Direction face) {
        return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
    }
}
