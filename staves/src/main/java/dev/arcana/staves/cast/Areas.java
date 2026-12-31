package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Area;
import dev.arcana.staves.network.SparkArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** What an {@link Area} does to the creatures, items and bolts around it, one turn at a time. */
final class Areas {

    private static final double MAX_LIFT = 0.35;
    private static final int STRAY_TRIES = 64;

    private Areas() {
    }

    /** @param strength what the shot's modifiers make of the area's damage */
    static void act(ServerLevel level, Bolt self, Entity caster, Vec3 at, Area area, double strength) {
        switch (area.kind()) {
            case PULL -> drag(level, self, at, area.radius(), -area.power());
            case PUSH -> drag(level, self, at, area.radius(), area.power());
            case GATHER -> gather(level, self, at, area.radius());
            case FREEZE -> {
                for (LivingEntity e : inside(level, at, area.radius())) {
                    if (e != caster && !CastManager.spares(caster, e)) {
                        chill(e, caster, (int) area.power());
                    }
                }
            }
            case HEAL -> inside(level, at, area.radius()).forEach(e -> e.heal((float) area.power()));
            case SHOCK -> {
                for (LivingEntity e : inside(level, at, area.radius())) {
                    if (strength > 0 && !CastManager.spares(caster, e)) {
                        e.hurtServer(level, new BoltHit(level.damageSources().indirectMagic(caster, caster),
                                e.getBoundingBox().getCenter(), true), (float) (area.power() * strength));
                        SparkArcPayload.send(level, at, e.getBoundingBox().getCenter(), false);
                    }
                }
            }
            case LIFT -> {
                for (LivingEntity e : inside(level, at, area.radius())) {
                    double up = e instanceof ServerPlayer player ? player.getKnownMovement().y : e.getDeltaMovement().y;
                    if (up < MAX_LIFT) {
                        shove(e, new Vec3(0.0, area.power(), 0.0));
                    }
                    e.resetFallDistance();
                }
            }
            case RAGE -> inside(level, at, area.radius()).forEach(e -> Conditions.enrage(e, (int) area.power()));
            case SHEEP, CHANGE -> {
                Thralls.Shape into = area.kind() == Area.Kind.SHEEP ? Thralls.Shape.SHEEP : Thralls.Shape.ANYTHING;
                for (LivingEntity e : inside(level, at, area.radius())) {
                    // As in Noita these two never touch a player.
                    if (e != caster && !(e instanceof Player) && !CastManager.spares(caster, e)) {
                        Thralls.change(e, into, (int) area.power());
                    }
                }
            }
            case ANIMALS -> {
                for (OtherShots.Shot shot : CastManager.shots(level, self, at, area.radius())) {
                    shot.stop();
                    Thralls.call(level, shot.pos(), Thralls.Who.ANIMAL);
                }
            }
            case WARP -> inside(level, at, area.radius()).forEach(e -> stray(level, e, area.power()));
            default -> {
                // waits, or is the bolt's own business
            }
        }
    }

    /** Away from {@code at} (toward it if negative): full strength in the middle, none at the edge. The caster too. */
    private static void drag(ServerLevel level, Bolt self, Vec3 at, double radius, double strength) {
        for (Entity e : level.getEntities((Entity) null, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand))) {
            Vec3 pull = pull(at, e.getBoundingBox().getCenter(), radius, strength);
            if (pull != Vec3.ZERO) {
                shove(e, pull);
            }
        }
        CastManager.drag(level, self, at, radius, strength);
    }

    /** Everyone alive within {@code radius} of {@code at}. */
    static List<LivingEntity> inside(ServerLevel level, Vec3 at, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand)
                        && e.getBoundingBox().distanceToSqr(at) <= radius * radius);
    }

    private static void gather(ServerLevel level, Bolt self, Vec3 at, double radius) {
        for (Entity e : level.getEntities((Entity) null, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                e -> e.isAlive() && (e instanceof LivingEntity || e instanceof ItemEntity) && !(e instanceof Player)
                        && !(e instanceof ArmorStand) && e.position().distanceToSqr(at) <= radius * radius)) {
            if (level.noCollision(e, e.getBoundingBox().move(at.subtract(e.position())))) {
                e.teleportTo(at.x, at.y, at.z);
                e.resetFallDistance();
            }
        }
        CastManager.gather(level, self, at, radius);
    }

    /** To a random place with room to stand, if one turns up in a few tries. */
    static void stray(ServerLevel level, LivingEntity e, double range) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < STRAY_TRIES; i++) {
            Vec3 by = new Vec3(r.nextDouble(-range, range), r.nextDouble(-range / 2, range / 2),
                    r.nextDouble(-range, range));
            AABB there = e.getBoundingBox().move(by);
            if (by.horizontalDistance() < range / 4) {
                continue; // that is hardly away
            }
            if (level.isLoaded(BlockPos.containing(there.getCenter())) && level.noCollision(e, there)
                    && !level.noCollision(e, there.move(0.0, -3.0, 0.0))) {
                Vec3 to = e.position().add(by);
                e.teleportTo(to.x, to.y, to.z);
                e.resetFallDistance();
                level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, 1.3f);
                return;
            }
        }
    }

    /** The change in speed of something at {@code there}. */
    static Vec3 pull(Vec3 at, Vec3 there, double radius, double strength) {
        Vec3 way = there.subtract(at);
        double dist = way.length();
        return dist > radius || dist < 0.4 ? Vec3.ZERO : way.scale(strength * (1.0 - dist / radius) / dist);
    }

    /** Adds to an entity's speed. A player's own game moves them, so theirs starts from how they really move. */
    static void shove(Entity e, Vec3 by) {
        if (e instanceof ServerPlayer player) {
            if (player.getAbilities().flying) {
                return;
            }
            player.setDeltaMovement(player.getKnownMovement().add(by));
        } else {
            e.push(by);
        }
        e.syncVelocity = true;
    }

    /** Barely able to move, and shivering, for {@code ticks}. */
    static void chill(LivingEntity living, Entity caster, int ticks) {
        living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 3), caster);
        living.setTicksFrozen(Math.max(living.getTicksFrozen(), living.getTicksRequiredToFreeze() - 1));
    }
}
