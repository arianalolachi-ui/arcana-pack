package dev.arcana.perks.state;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.engine.Perks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Restless Spores: while an enemy is near, spines fly out of the player, and now and then a pod that swells and bursts. */
public final class Spores {

    private static final DustParticleOptions POD = new DustParticleOptions(0xB07CD6, 1.6F);
    private static final int MOST_PODS = 12;

    private record Pod(ServerPlayer owner, ServerLevel level, Vec3 at, int bursts) {
    }

    private static final List<Pod> PODS = new ArrayList<>();

    private Spores() {
    }

    static void clear() {
        PODS.clear();
    }

    public static void tick(ServerPlayer player, int now) {
        int copies = Collections.frequency(PerkManager.taken(player), Perks.RESTLESS_SPORES.id());
        if (copies == 0 || now % AllyRules.SPORE_TICKS != 0 || !player.isAlive() || player.isSpectator()
                || !FoePerks.isFoeWithin(player, AllyRules.SPORE_RANGE)) {
            return;
        }
        RandomSource random = player.getRandom();
        Vec3 from = player.getBoundingBox().getCenter();
        for (int i = 0; i < copies; i++) {
            int roll = random.nextInt(10);
            if (roll == 9) {
                grow(player, from.add(random.nextGaussian() * 1.5, 0.3, random.nextGaussian() * 1.5), now);
            } else if (roll >= 3) {
                spines(player, from, roll >= 6 ? 5 : 2);
            }
        }
    }

    private static void grow(ServerPlayer player, Vec3 at, int now) {
        if (PODS.size() < MOST_PODS) {
            PODS.add(new Pod(player, player.level(), at, now + AllyRules.POD_TICKS));
        }
    }

    public static void spines(ServerPlayer player, Vec3 from, int count) {
        RandomSource random = player.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6 + 0.2, random.nextGaussian());
            Shots.fire(player, EnemyShot.PELLET, from, from.add(way), AllyRules.SPINE_FACTOR);
        }
    }

    public static void tickPods(int now) {
        for (Iterator<Pod> it = PODS.iterator(); it.hasNext(); ) {
            Pod pod = it.next();
            if (pod.owner.isRemoved()) {
                it.remove();
                continue;
            }
            int left = pod.bursts - now;
            double size = 0.1 + 0.3 * (1.0 - (double) left / AllyRules.POD_TICKS);
            pod.level.sendParticles(POD, pod.at.x, pod.at.y, pod.at.z, 3, size, size, size, 0.0);
            if (left <= 0) {
                it.remove();
                // It breaks nothing, or it would dig the ground from under your feet.
                PerkBlasts.add(pod.level, pod.owner, pod.at, AllyRules.POD_RADIUS, AllyRules.POD_DAMAGE, false);
                spines(pod.owner, pod.at, AllyRules.SPINES_FROM_POD);
                pod.level.playSound(null, pod.at.x, pod.at.y, pod.at.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS,
                        1.0F, 0.7F);
            }
        }
    }
}
