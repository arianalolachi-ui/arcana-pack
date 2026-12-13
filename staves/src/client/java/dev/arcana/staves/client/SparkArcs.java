package dev.arcana.staves.client;

import dev.arcana.staves.network.SparkArcPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Draws spark bolts as small lightning: each tick's path becomes a jagged streak of tiny bright dust, kinked
 * sideways at a few points and sometimes forking, with a light blue head. Small dust lives only a few ticks, so the
 * streak flickers and fades behind the bolt like an arc. An impact throws a few short arcs out from the hit.
 *
 * <p>Bounded (rule 6): at most {@link #ARC_BUDGET} streaks are drawn per client tick, however many bolts fly.
 */
public final class SparkArcs {

    private static final ParticleOptions CORE = new DustParticleOptions(0xEAF8FF, 0.22f);
    private static final ParticleOptions FORK = new DustParticleOptions(0xCFEFFF, 0.17f);
    private static final ParticleOptions HEAD = new DustParticleOptions(0x7FD8FF, 0.38f);

    private static final double KINK_EVERY = 0.35;  // blocks between kinks
    private static final double KINK_SIZE = 0.13;   // max sideways jump at a kink
    private static final double DOT_SPACING = 0.06; // blocks between dust dots along the streak
    private static final double FORK_CHANCE = 0.35;
    private static final int ARC_BUDGET = 60;

    private static int arcsThisTick = 0;

    private SparkArcs() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(SparkArcPayload.TYPE, (payload, context) -> receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> arcsThisTick = 0);
    }

    private static void receive(SparkArcPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || arcsThisTick >= ARC_BUDGET) {
            return;
        }
        arcsThisTick++;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 from = new Vec3(p.fx(), p.fy(), p.fz());
        Vec3 to = new Vec3(p.tx(), p.ty(), p.tz());
        if (p.impact()) {
            int arcs = 3 + r.nextInt(2);
            for (int i = 0; i < arcs; i++) {
                streak(level, r, to, to.add(randomUnit(r).scale(0.35 + r.nextDouble() * 0.3)), FORK, false);
            }
            level.addParticle(HEAD, to.x, to.y, to.z, 0, 0, 0);
            return;
        }
        streak(level, r, from, to, CORE, true);
        level.addParticle(HEAD, to.x, to.y, to.z, 0, 0, 0);
    }

    /** A jagged line of dust from {@code a} to {@code b}; with {@code mayFork}, sometimes a short side branch. */
    private static void streak(ClientLevel level, ThreadLocalRandom r, Vec3 a, Vec3 b, ParticleOptions dot,
                               boolean mayFork) {
        Vec3 seg = b.subtract(a);
        double len = seg.length();
        if (len < 1.0e-4) {
            return;
        }
        Vec3 dir = seg.scale(1.0 / len);
        Vec3 side1 = perpendicular(dir);
        Vec3 side2 = dir.cross(side1);
        int kinks = Math.max(2, (int) Math.ceil(len / KINK_EVERY));
        Vec3 prev = a;
        for (int k = 1; k <= kinks; k++) {
            Vec3 next = a.add(seg.scale(k / (double) kinks));
            if (k < kinks) {
                next = next.add(side1.scale((r.nextDouble() * 2 - 1) * KINK_SIZE))
                        .add(side2.scale((r.nextDouble() * 2 - 1) * KINK_SIZE));
            }
            dots(level, prev, next, dot);
            if (mayFork && k < kinks && r.nextDouble() < FORK_CHANCE / kinks * 2) {
                Vec3 forkDir = dir.scale(0.6).add(randomUnit(r)).normalize();
                streak(level, r, next, next.add(forkDir.scale(0.2 + r.nextDouble() * 0.25)), FORK, false);
            }
            prev = next;
        }
    }

    private static void dots(ClientLevel level, Vec3 a, Vec3 b, ParticleOptions dot) {
        Vec3 seg = b.subtract(a);
        int n = Math.max(1, (int) Math.ceil(seg.length() / DOT_SPACING));
        for (int i = 0; i < n; i++) {
            Vec3 pt = a.add(seg.scale(i / (double) n));
            level.addParticle(dot, pt.x, pt.y, pt.z, 0, 0, 0);
        }
    }

    private static Vec3 perpendicular(Vec3 dir) {
        Vec3 axis = Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        return dir.cross(axis).normalize();
    }

    private static Vec3 randomUnit(ThreadLocalRandom r) {
        Vec3 v;
        do {
            v = new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1);
        } while (v.lengthSqr() > 1.0 || v.lengthSqr() < 1.0e-4);
        return v.normalize();
    }
}
