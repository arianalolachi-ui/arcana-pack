package dev.arcana.bestiary.entity;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.combat.Incoming;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.Chase;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Shield;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/** What a guardian has that no other enemy does: how it arrives, its shields, and a Wroth Keeper's way through walls. */
final class Guarding {

    /** The whirl of light before it is there. */
    static final int ARRIVES_TICKS = 60;
    /** Faster than this no bolt gets into a shield unseen. */
    private static final double FASTEST_BOLT = 8.0;
    private static final DustParticleOptions LIGHT = new DustParticleOptions(0xFF6AD8, 1.2f);

    private final ArcanaEnemy me;
    private final SplittableRandom dice;
    private final List<Shield> shields;
    private int arriving;
    private boolean chasing;
    private boolean rushing;

    Guarding(ArcanaEnemy me, SplittableRandom dice) {
        this.me = me;
        this.dice = dice;
        this.shields = me.kind().shells().stream().map(Shield::new).toList();
    }

    void arrive() {
        arriving = ARRIVES_TICKS;
        me.setInvisible(true);
    }

    boolean isArriving() {
        return arriving > 0;
    }

    /** Whether it is on its straight way to someone, and nothing else steers it. */
    boolean isRushing() {
        return rushing;
    }

    void save(ValueOutput output) {
        output.putInt("arriving", arriving);
        output.putBoolean("chasing", chasing);
    }

    void load(ValueInput input) {
        arriving = input.getIntOr("arriving", 0);
        chasing = input.getBooleanOr("chasing", false);
        me.setInvisible(arriving > 0);
    }

    /** Returns false while there is nothing here yet but light. */
    boolean tick(ServerLevel level) {
        Vec3 at = me.getBoundingBox().getCenter();
        if (arriving > 0) {
            me.setDeltaMovement(Vec3.ZERO);
            me.setInvisible(true); // Minecraft works this out anew from the effects on it
            whirl(level, at);
            if (--arriving == 0) {
                me.setInvisible(false);
                level.sendParticles(LIGHT, at.x, at.y, at.z, 80, 0.5, 1.0, 0.5, 0.1);
                me.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3.0f, 0.6f);
            }
            return false;
        }
        guard(level, at);
        if (me.kind() == EnemyType.WROTH_KEEPER) {
            chase(level, at);
        }
        return true;
    }

    private void whirl(ServerLevel level, Vec3 at) {
        double r = 0.4 + 1.6 * arriving / ARRIVES_TICKS;
        for (int i = 0; i < 4; i++) {
            double a = arriving * 0.45 + i * Math.PI / 2;
            level.sendParticles(LIGHT, at.x + Math.cos(a) * r, at.y + Math.sin(arriving * 0.2 + i) * 1.1, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 2, 0.3, 0.6, 0.3, 0.0);
        if (arriving % 15 == 0) {
            me.playSound(SoundEvents.PORTAL_AMBIENT, 1.5f, 2.0f - (float) arriving / ARRIVES_TICKS);
        }
    }

    // ---------------------------------------------------------------------------------------------------------- shield

    /** Which of its shields are up, one bit each. */
    int shieldsUp() {
        int up = 0;
        for (int i = 0; i < shields.size(); i++) {
            up |= shields.get(i).isUp() ? 1 << i : 0;
        }
        return up;
    }

    private void guard(ServerLevel level, Vec3 at) {
        shields.forEach(Shield::tick);
        double out = shields.getFirst().radius();
        for (AirShot shot : Shots.near(level, at, out + 4.0)) {
            if (shot.shooter() != me && !Shots.sameSide(me, shot.shooter())
                    && stops(level, at, shot.pos(), shot.velocity(), shot.kind().hit().damage())) {
                shot.stop();
            }
        }
        if (me.isFriend()) {
            return;
        }
        for (Incoming.Bolt bolt : Incoming.get().near(level, at, out + FASTEST_BOLT)) {
            if (stops(level, at, bolt.pos(), bolt.velocity(), bolt.damage())) {
                bolt.stop().run();
            }
        }
    }

    private boolean stops(ServerLevel level, Vec3 at, Vec3 pos, Vec3 velocity, double damage) {
        Vec3 from = pos.subtract(at);
        for (Shield shield : shields) {
            if (Shield.enters(shield.radius(), from.x, from.y, from.z, velocity.x, velocity.y, velocity.z) && shield.stops(damage)) {
                Vec3 on = at.add(from.normalize().scale(shield.radius()));
                level.sendParticles(LIGHT, on.x, on.y, on.z, 10, 0.2, 0.2, 0.2, 0.05);
                me.playSound(SoundEvents.SHIELD_BLOCK.value(), 0.8f, 1.7f);
                return true;
            }
        }
        return false;
    }

    // ----------------------------------------------------------------------------------------------------------- chase

    private void chase(ServerLevel level, Vec3 at) {
        rushing = false;
        ServerPlayer them = me.isFriend() ? null : level.players().stream().filter(me::fair)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(me))).orElse(null);
        Vec3 way = them == null ? Vec3.ZERO : them.getBoundingBox().getCenter().subtract(at);
        if (them != null && !chasing && me.tickCount % 10 == 0) {
            chasing = Chase.starts(way.length(), me.hasLineOfSight(them));
        }
        if (them != null && chasing) {
            double speed = Chase.speed(way.length());
            if (speed > 0.0) {
                rushing = true;
                me.setDeltaMovement(way.normalize().scale(speed));
                me.needsSync = true;
                float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0f;
                me.setYRot(yaw);
            }
        }
        // Somewhere it can't stay it goes on being a ghost until it is out.
        me.noPhysics = rushing || !level.noCollision(me);
        if (chasing && me.tickCount % Chase.EATS_EVERY == 0 && level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            eat(level, at);
        }
    }

    private void eat(ServerLevel level, Vec3 at) {
        double r = Chase.EATS;
        int crumbs = 2;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at.subtract(r, r, r)), BlockPos.containing(at.add(r, r, r)))) {
            BlockState state = level.getBlockState(p);
            if (state.isAir() || state.hasBlockEntity() || Vec3.atCenterOf(p).distanceToSqr(at) > r * r
                    || !Chase.eats(state.getDestroySpeed(level, p)) && state.getFluidState().isEmpty()
                    || dice.nextDouble() >= Chase.EATS_SHARE) {
                continue;
            }
            if (crumbs-- > 0) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p.immutable(), Block.getId(state));
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
