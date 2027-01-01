package dev.arcana.bestiary.entity;

import dev.arcana.bestiary.api.WormHooks;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.engine.Attack;
import dev.arcana.bestiary.engine.Burrow;
import dev.arcana.bestiary.engine.EnemyShot.Velocity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.SplittableRandom;

/**
 * What a worm does instead of thinking like the others: it swims through the ground after whoever is near, walls or not, bites
 * what its head touches and, if it is that kind, eats its way. Its rules are in {@link Burrow}.
 */
final class Burrowing {

    private static final double WANDERS = 8.0;
    private static final int LOOK_EVERY = 40;
    /** Circling someone this close for so long without a bite, it lets go of them for a while. */
    private static final double CLOSE = 4.0;
    private static final int PATIENCE = 83;
    private static final int LETS_GO = 60;
    private static final int CRUMBS_EVERY = 5;

    private final ArcanaEnemy worm;
    private final Burrow rules;
    private final Attack bite;
    private final SplittableRandom dice;

    private LivingEntity prey;
    private Vec3 goal;
    private int lookIn;
    private int biteIn;
    private int closeFor;

    Burrowing(ArcanaEnemy worm, Burrow rules, SplittableRandom dice) {
        this.worm = worm;
        this.rules = rules;
        this.bite = worm.kind().stats().attacks().getFirst();
        this.dice = dice;
    }

    /** Whoever hurts it is next. */
    void provoke(LivingEntity attacker) {
        if (WormHooks.appeal(attacker) < 0) {
            return;
        }
        prey = attacker;
        lookIn = LOOK_EVERY;
        closeFor = 0;
    }

    void tick(ServerLevel level) {
        Vec3 at = worm.getBoundingBox().getCenter();
        look(level, at);
        Vec3 fear = worm.isFriend() ? null : WormHooks.fear(level, at);
        if (fear != null) {
            prey = null;
            worm.setTarget(null);
        }
        Vec3 to = fear != null ? at.subtract(fear)
                : (prey != null ? prey.getBoundingBox().getCenter() : goal).subtract(at);
        Vec3 v = worm.getDeltaMovement();
        Velocity next = rules.next(new Velocity(v.x, v.y, v.z), to.x, to.y, to.z, inGround(level, at), prey != null);
        v = turnedAway(level, at, new Vec3(next.x(), next.y(), next.z()));
        worm.setDeltaMovement(v);
        worm.needsSync = true;
        face(v);
        if (rules.eats() > 0.0 && WormHooks.dig(level) && level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            eat(level, at.add(v));
        }
        bite(level);
    }

    private void look(ServerLevel level, Vec3 at) {
        if (prey != null && (!worm.fair(prey) || prey.distanceTo(worm) > feels(prey) * 1.5)) {
            prey = null;
            lookIn = 0;
        }
        if (prey != null && prey.distanceToSqr(at) < CLOSE * CLOSE && ++closeFor > PATIENCE) {
            prey = null;
            closeFor = 0;
            goal = somewhere(at);
            lookIn = LETS_GO;
        }
        if (goal == null || --lookIn <= 0) {
            lookIn = LOOK_EVERY;
            goal = somewhere(at);
            LivingEntity nearest = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(Burrow.feels(Integer.MAX_VALUE - 1)),
                    e -> wants(level, e) && e.getBoundingBox().intersects(new AABB(at, at).inflate(feels(e)))).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
            if (nearest != null && nearest != prey) {
                closeFor = 0;
                worm.playSound(EnemySounds.notice(worm.kind()), 1.0f, worm.getVoicePitch());
            }
            prey = nearest != null ? nearest : prey;
        }
        worm.setTarget(prey);
    }

    private static double feels(LivingEntity who) {
        return Burrow.feels(WormHooks.appeal(who));
    }

    private boolean wants(ServerLevel level, LivingEntity who) {
        return worm.hunts(level, who) && WormHooks.appeal(who) >= 0;
    }

    private Vec3 somewhere(Vec3 at) {
        return at.add(dice.nextDouble(-WANDERS, WANDERS), dice.nextDouble(-WANDERS, WANDERS) * 0.5, dice.nextDouble(-WANDERS, WANDERS));
    }

    /** Whether there is ground to push against: around its head, or on two sides of the tunnel it is eating. */
    private boolean inGround(ServerLevel level, Vec3 at) {
        if (solid(level, at)) {
            return true;
        }
        double out = rules.eats() > 0.0 ? rules.eats() + 0.7 : 0.6;
        int sides = 0;
        for (int i = 0; i < 6; i++) {
            double d = i % 2 == 0 ? out : -out;
            sides += solid(level, at.add(i / 2 == 0 ? d : 0.0, i / 2 == 1 ? d : 0.0, i / 2 == 2 ? d : 0.0)) ? 1 : 0;
        }
        return sides >= 2;
    }

    private static boolean solid(ServerLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        return !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Off anything too hard for it, and off the edge of the loaded world, as light off a mirror. */
    private Vec3 turnedAway(ServerLevel level, Vec3 at, Vec3 v) {
        double nose = worm.getBbWidth() * 0.5 + 0.1;
        boolean x = stops(level, at.add(v.x + Math.signum(v.x) * nose, 0.0, 0.0));
        boolean y = stops(level, at.add(0.0, v.y + Math.signum(v.y) * nose, 0.0));
        boolean z = stops(level, at.add(0.0, 0.0, v.z + Math.signum(v.z) * nose));
        if (!x && !y && !z && stops(level, at.add(v).add(v.normalize().scale(nose)))) {
            x = y = z = true; // straight into a corner
        }
        return new Vec3(x ? -v.x : v.x, y ? -v.y : v.y, z ? -v.z : v.z);
    }

    private static boolean stops(ServerLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        if (!level.isLoaded(p)) {
            return true;
        }
        BlockState state = level.getBlockState(p);
        return !state.getCollisionShape(level, p).isEmpty() && Burrow.stoppedBy(state.getDestroySpeed(level, p));
    }

    private void face(Vec3 v) {
        if (v.lengthSqr() < 1.0e-6) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(v.z, v.x)) - 90.0f;
        worm.setYRot(yaw);
        worm.yBodyRot = yaw;
        worm.setYHeadRot(yaw);
        worm.setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
    }

    private void eat(ServerLevel level, Vec3 at) {
        boolean crumbs = worm.tickCount % CRUMBS_EVERY == 0;
        double r = rules.eats();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at.subtract(r, r, r)), BlockPos.containing(at.add(r, r, r)))) {
            if (Vec3.atCenterOf(p).distanceToSqr(at) > r * r) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            // What holds something keeps it, and liquids flow in by themselves.
            if (state.isAir() || state.hasBlockEntity() || state.getCollisionShape(level, p).isEmpty()
                    || Burrow.stoppedBy(state.getDestroySpeed(level, p))) {
                continue;
            }
            if (crumbs) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p.immutable(), Block.getId(state));
                crumbs = false;
            }
            level.removeBlock(p, false);
        }
    }

    private void bite(ServerLevel level) {
        if (--biteIn > 0) {
            return;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, worm.getBoundingBox().inflate(0.2),
                e -> e == prey && worm.fair(e) || wants(level, e))) {
            if (e.hurtServer(level, EnemyDamage.blow(level, worm), (float) bite.rollDamage(dice))) {
                closeFor = 0;
                biteIn = bite.cooldownTicks();
            }
        }
        if (biteIn > 0) {
            worm.playSound(EnemySounds.blow(worm.kind()), 1.0f, worm.getVoicePitch());
        }
    }
}
