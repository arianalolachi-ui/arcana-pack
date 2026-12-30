package dev.arcana.bestiary.entity;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/** The way a worm's head has come. Its body follows it, so only the client needs this, to draw it. */
public final class Trail {

    private static final double STEP = 0.1;
    private static final int LONGEST = 80;

    /** Newest first. */
    private final Deque<Vec3> points = new ArrayDeque<>();

    void add(Vec3 at) {
        if (points.isEmpty() || points.getFirst().distanceToSqr(at) > STEP * STEP) {
            points.addFirst(at);
            if (points.size() > LONGEST) {
                points.removeLast();
            }
        }
    }

    /**
     * Where the parts behind the head are: each {@code spacing} further back along the way.
     *
     * @param head where the head is now
     * @param back the way out behind it, for a worm that has not come far enough yet
     */
    public Vec3[] parts(Vec3 head, Vec3 back, int count, double spacing) {
        Vec3[] parts = new Vec3[count];
        Vec3 last = head;
        double need = spacing;
        int n = 0;
        for (Vec3 p : points) {
            double leg = last.distanceTo(p);
            while (n < count && leg >= need && leg > 1.0e-6) {
                last = last.lerp(p, need / leg);
                parts[n++] = last;
                leg = last.distanceTo(p);
                need = spacing;
            }
            if (n == count) {
                return parts;
            }
            need -= leg;
            last = p;
        }
        while (n < count) {
            last = last.add(back.scale(need));
            parts[n++] = last;
            need = spacing;
        }
        return parts;
    }
}
