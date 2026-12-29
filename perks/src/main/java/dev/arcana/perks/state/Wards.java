package dev.arcana.perks.state;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.engine.WardRules;
import dev.arcana.perks.spirit.FamishedSpirit;
import dev.arcana.staves.cast.AirBolt;
import dev.arcana.staves.cast.CastManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The perks that deal with shots in the air near a player: Arcane Bubble, Warding Aura, Warding Gaze, Guarded Back,
 * Thick Air, Slipstream, Sidestep and Famished Spirit. They look one tick ahead, since a shot covers more than a block in
 * one. As in Noita the fields work on your own shots too; another player's are left alone (ours).
 */
public final class Wards {

    private static final List<Perk> ALL = List.of(Perks.ARCANE_BUBBLE, Perks.WARDING_AURA, Perks.WARDING_GAZE,
            Perks.GUARDED_BACK, Perks.THICK_AIR, Perks.SLIPSTREAM, Perks.SIDESTEP, Perks.FAMISHED_SPIRIT);
    private static final double JITTER = 0.35;
    private static final double[] STEPS = {1.0, 0.8, 0.6, 0.4};
    private static final DustParticleOptions BLUE = new DustParticleOptions(0x7FD8FF, 1.0F);
    private static final DustParticleOptions PALE = new DustParticleOptions(0xDCE6FF, 0.7F);

    private static final Map<ServerPlayer, WardRules.Bubble> BUBBLES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_DODGE = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> FED_UNTIL = new WeakHashMap<>();

    private Wards() {
    }

    static void clear() {
        BUBBLES.clear();
        LAST_DODGE.clear();
        FED_UNTIL.clear();
    }

    public static void tick(ServerPlayer player, int now) {
        List<String> taken = PerkManager.taken(player);
        if (!player.isAlive() || player.isSpectator() || ALL.stream().noneMatch(p -> taken.contains(p.id()))) {
            return;
        }
        ServerLevel level = player.level();
        int bubbles = count(taken, Perks.ARCANE_BUBBLE);
        WardRules.Bubble bubble = bubbles == 0 ? null : BUBBLES.computeIfAbsent(player, p -> new WardRules.Bubble());
        if (bubble != null) {
            bubble.tick();
        }
        Vec3 centre = player.getBoundingBox().getCenter();
        for (AirShot shot : Shots.near(level, centre, WardRules.REACH)) {
            boolean foreign = !(shot.shooter() instanceof Player);
            if (!foreign && shot.shooter() != player) {
                continue;
            }
            if (foreign) {
                double nearest = nearest(shot.pos().subtract(centre), shot.velocity());
                if (nearest <= WardRules.DODGE_RADIUS && taken.contains(Perks.SIDESTEP.id()) && dodge(player, shot, now)) {
                    return; // somewhere else now; the rest is looked at next tick, from there
                }
                if (eaten(player, shot, now) || bubble != null && blocked(level, bubble, shot, nearest, bubbles)) {
                    shot.stop();
                    continue;
                }
                if (nearest <= WardRules.PHASE_RADIUS && phases(player, taken)) {
                    past(level, centre, shot);
                    continue;
                }
            }
            if (deleted(player, centre, taken, shot.pos(), shot.velocity())) {
                shot.stop();
                continue;
            }
            shot.redirect(shot.pos(), bent(player, centre, taken, shot.pos(), shot.velocity()));
        }
        if (taken.contains(Perks.WARDING_AURA.id()) || taken.contains(Perks.WARDING_GAZE.id())
                || taken.contains(Perks.GUARDED_BACK.id()) || taken.contains(Perks.THICK_AIR.id())) {
            for (AirBolt bolt : CastManager.near(player, centre, WardRules.REACH)) {
                if (deleted(player, centre, taken, bolt.pos(), bolt.velocity())) {
                    bolt.stop();
                } else {
                    bolt.redirect(bolt.pos(), bent(player, centre, taken, bolt.pos(), bolt.velocity()));
                }
            }
        }
    }

    /** Whether a Famished Spirit of this player ate just now, so that their shots hurt more. */
    public static boolean isFed(Player player) {
        return player instanceof ServerPlayer p && FED_UNTIL.getOrDefault(p, -1) > p.level().getServer().getTickCount();
    }

    // ---- The fields ----

    /** The velocity a shot has after Thick Air, Warding Aura and Warding Gaze. */
    private static Vec3 bent(ServerPlayer player, Vec3 centre, List<String> taken, Vec3 pos, Vec3 velocity) {
        Vec3 way = pos.subtract(centre);
        double distance = way.length();
        double speed = velocity.length();
        Vec3 out = velocity;
        int thick = count(taken, Perks.THICK_AIR);
        if (thick > 0 && distance <= WardRules.SLOW_RADIUS && speed > WardRules.SLOW_ENOUGH) {
            out = out.scale(WardRules.slow(thick));
        }
        if (distance < 1.0E-3) {
            return out;
        }
        Vec3 away = way.scale(1.0 / distance);
        int aura = count(taken, Perks.WARDING_AURA);
        if (aura > 0) {
            Vec3 side = new Vec3(player.getRandom().nextGaussian(), player.getRandom().nextGaussian(),
                    player.getRandom().nextGaussian()).scale(JITTER);
            out = out.add(away.add(side).normalize().scale(WardRules.auraPush(distance, aura)));
        }
        int gaze = count(taken, Perks.WARDING_GAZE);
        if (gaze > 0) {
            out = out.add(away.scale(WardRules.gazePush(distance, away.dot(player.getLookAngle()), gaze)));
        }
        double most = Math.max(speed, WardRules.TOP_SPEED);
        if (out.lengthSqr() > most * most) {
            out = out.normalize().scale(most);
        }
        if (out != velocity && aura + gaze > 0) {
            player.level().sendParticles(PALE, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        return out;
    }

    /** Guarded Back: whatever is, or is about to be, close behind the player is gone. */
    private static boolean deleted(ServerPlayer player, Vec3 centre, List<String> taken, Vec3 pos, Vec3 velocity) {
        if (!taken.contains(Perks.GUARDED_BACK.id())) {
            return false;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, player.getYRot());
        for (double t = 0.0; t <= 1.0; t += 0.5) {
            Vec3 way = pos.add(velocity.scale(t)).subtract(centre);
            if (way.length() <= WardRules.BACK_RADIUS && WardRules.behind(way.multiply(1.0, 0.0, 1.0).normalize().dot(ahead))) {
                puff(player.level(), pos, 5);
                return true;
            }
        }
        return false;
    }

    // ---- Shots that are about to hit ----

    private static boolean blocked(ServerLevel level, WardRules.Bubble bubble, AirShot shot, double nearest, int copies) {
        int layer = bubble.stops(nearest, cost(shot.kind()), copies);
        if (layer < 0) {
            return false;
        }
        boolean broke = bubble.isDown(layer);
        Vec3 at = shot.pos();
        level.sendParticles(BLUE, at.x, at.y, at.z, broke ? 30 : 12, 0.25, 0.25, 0.25, 0.0);
        level.playSound(null, at.x, at.y, at.z, (broke ? SoundEvents.SHIELD_BREAK : SoundEvents.SHIELD_BLOCK).value(),
                SoundSource.PLAYERS, 0.7F, broke ? 1.3F : 1.6F);
        return true;
    }

    /** What it takes out of a bubble: its hit, and part of its blast. */
    private static double cost(EnemyShot kind) {
        return kind.hit().damage() + (kind.blast() == null ? 0.0 : kind.blast().damage() / 4.0);
    }

    private static boolean eaten(ServerPlayer player, AirShot shot, int now) {
        for (FamishedSpirit spirit : FamishedSpirit.of(player)) {
            if (spirit.isHungry(now) && nearest(shot.pos().subtract(spirit.position()), shot.velocity()) <= WardRules.MOUTH_RADIUS) {
                spirit.eat(shot.pos(), now);
                FED_UNTIL.put(player, now + WardRules.FED_TICKS);
                return true;
            }
        }
        return false;
    }

    private static boolean phases(ServerPlayer player, List<String> taken) {
        int copies = count(taken, Perks.SLIPSTREAM);
        return copies > 0 && player.getRandom().nextDouble() < WardRules.phaseChance(copies);
    }

    /** Puts a shot on the far side of the player, going on the way it went. */
    private static void past(ServerLevel level, Vec3 centre, AirShot shot) {
        Vec3 way = shot.velocity().lengthSqr() < 1.0E-6 ? centre.subtract(shot.pos()) : shot.velocity();
        Vec3 to = centre.add(way.normalize().scale(WardRules.PHASE_JUMP));
        puff(level, shot.pos(), 4);
        puff(level, to, 4);
        shot.redirect(to, shot.velocity());
    }

    /** A hop to the side, out of the way of a shot. */
    private static boolean dodge(ServerPlayer player, AirShot shot, int now) {
        Integer last = LAST_DODGE.get(player);
        if (last != null && now - last < WardRules.DODGE_WAIT) {
            return false;
        }
        Vec3 way = shot.velocity().multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0E-6 ? player.getLookAngle().multiply(1.0, 0.0, 1.0) : way;
        Vec3 side = new Vec3(-way.z, 0.0, way.x).normalize();
        side = player.getRandom().nextBoolean() ? side : side.reverse();
        for (double part : STEPS) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                if (WhenHurt.hop(player, player.position().add(side.scale(sign * part * WardRules.DODGE_JUMP)))) {
                    LAST_DODGE.put(player, now);
                    return true;
                }
            }
        }
        return false;
    }

    private static double nearest(Vec3 from, Vec3 velocity) {
        return WardRules.nearest(from.x, from.y, from.z, velocity.x, velocity.y, velocity.z);
    }

    private static void puff(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, count, 0.1, 0.1, 0.1, 0.0);
    }

    private static int count(List<String> taken, Perk perk) {
        return Collections.frequency(taken, perk.id());
    }
}
