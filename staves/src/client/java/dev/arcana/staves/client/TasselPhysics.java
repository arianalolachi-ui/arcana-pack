package dev.arcana.staves.client;

import dev.arcana.staves.cast.StaffGeometry;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Cloth physics for staff tassels (mesh material "tassel", see client/mesh/MeshStaffRenderer).
 *
 * <p>Each staff-holding player nearby gets two short chains (one per tassel) of {@link #POINTS} points, simulated
 * every client tick with Verlet integration: gravity pulls them down, damping settles them, and the staff's own
 * motion pushes them the other way (walking, jumping, turning, and the cast swings, which fling them hardest).
 * Segment lengths are then restored a few times, so a chain bends and swings but never stretches. The renderer
 * bends each tassel along its chain, interpolated between ticks so it moves smoothly at any frame rate.
 *
 * <p>Chains live in the staff's own frame (x right, y up along the staff, z back) in units of one tassel length,
 * with the top point fixed at the origin. The staff's frame is taken as upright and facing the way the player
 * faces: an approximation of the real held pose that is good enough for cloth.
 *
 * <p>Bounded: players within {@link #RANGE} blocks only, 2 chains of 7 points each; idle states are dropped.
 */
public final class TasselPhysics {

    public static final int POINTS = 7;
    private static final int SEGMENTS = POINTS - 1;
    private static final double RANGE = 32.0;
    /** Tassel length in blocks (the Vaelen skin's), to turn the staff's motion into tassel lengths. */
    private static final double LENGTH = 0.32;
    /** Gravity per tick squared, in tassel lengths (about real gravity at this size). */
    private static final double GRAVITY = 0.024 / LENGTH;
    /** How much of the swing arc's motion the staff itself makes (the arc is drawn far out, see StaffSwing). */
    private static final double SWING_SHARE = 0.18;
    /** Velocity kept each tick; the two tassels differ a little so they don't move in lockstep. */
    private static final double[] DAMPING = {0.90, 0.925};
    private static final int ITERATIONS = 4;
    /** A jump in position larger than this (blocks per tick) is a teleport, not motion. */
    private static final double TELEPORT = 3.0;

    private static final class State {
        final double[][] cur = new double[2][POINTS * 3];
        final double[][] prev = new double[2][POINTS * 3];
        final double[][] lastTick = new double[2][POINTS * 3];
        Vec3 p1;
        Vec3 p2;
        long seen;

        State() {
            for (int k = 0; k < 2; k++) {
                for (int i = 0; i < POINTS; i++) {
                    cur[k][i * 3 + 1] = -(double) i / SEGMENTS;
                }
                System.arraycopy(cur[k], 0, prev[k], 0, cur[k].length);
                System.arraycopy(cur[k], 0, lastTick[k], 0, cur[k].length);
            }
        }
    }

    private static final Map<Integer, State> BY_PLAYER = new HashMap<>();
    /** The stack each simulated player holds right now, so the renderer (which only sees the stack) finds it. */
    private static final Map<ItemStack, State> BY_STACK = new WeakHashMap<>();
    private static long tick;

    private TasselPhysics() {
    }

    /** Called every client tick. */
    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            BY_PLAYER.clear();
            BY_STACK.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        tick++;
        BY_STACK.clear();
        for (Player player : mc.level.players()) {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof StaffItem) || player.distanceToSqr(mc.player) > RANGE * RANGE) {
                continue;
            }
            State s = BY_PLAYER.computeIfAbsent(player.getId(), id -> new State());
            s.seen = tick;
            step(mc, player, stack, s);
            BY_STACK.put(stack, s);
        }
        for (Iterator<State> it = BY_PLAYER.values().iterator(); it.hasNext(); ) {
            if (it.next().seen != tick) {
                it.remove();
            }
        }
    }

    private static void step(Minecraft mc, Player player, ItemStack stack, State s) {
        boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 pos = firstPerson ? StaffGeometry.crystalFirstPerson(player, 1.0f) : StaffGeometry.crystalThirdPerson(player);
        StaffSwing.Swing swing = StaffSwing.current(stack);
        if (swing != null) {
            pos = pos.add(StaffSwing.arcOffset(player, swing).scale(SWING_SHARE));
        }

        // The staff's acceleration this tick, in its own frame.
        double ax = 0, ay = 0, az = 0;
        if (s.p1 != null && s.p2 != null && pos.distanceTo(s.p1) < TELEPORT && s.p1.distanceTo(s.p2) < TELEPORT) {
            Vec3 a = pos.subtract(s.p1.scale(2.0)).add(s.p2);
            double yaw = Math.toRadians(firstPerson ? player.getYRot() : player.yBodyRot);
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            ax = a.dot(right) / LENGTH;
            ay = a.y / LENGTH;
            az = -a.dot(forward) / LENGTH;
        }
        s.p2 = s.p1;
        s.p1 = pos;

        // In first person the staff is drawn in the view, so looking up or down tilts gravity against it.
        double gy = -GRAVITY, gz = 0;
        if (firstPerson) {
            double pitch = Math.toRadians(player.getXRot());
            gy = -GRAVITY * Math.cos(pitch);
            gz = -GRAVITY * Math.sin(pitch);
        }

        for (int k = 0; k < 2; k++) {
            double[] c = s.cur[k], p = s.prev[k];
            System.arraycopy(c, 0, s.lastTick[k], 0, c.length);
            for (int i = 1; i < POINTS; i++) {
                int j = i * 3;
                for (int d = 0; d < 3; d++) {
                    double force = d == 0 ? -ax : d == 1 ? gy - ay : gz - az;
                    double v = (c[j + d] - p[j + d]) * DAMPING[k];
                    p[j + d] = c[j + d];
                    c[j + d] += v + force;
                }
            }
            for (int it = 0; it < ITERATIONS; it++) {
                constrain(c);
            }
        }
    }

    /** Puts every segment back to its length, top down (the top point stays fixed at the origin). */
    private static void constrain(double[] c) {
        double seg = 1.0 / SEGMENTS;
        c[0] = 0;
        c[1] = 0;
        c[2] = 0;
        for (int i = 1; i < POINTS; i++) {
            int a = (i - 1) * 3, b = i * 3;
            double dx = c[b] - c[a], dy = c[b + 1] - c[a + 1], dz = c[b + 2] - c[a + 2];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1.0e-9) {
                dx = 0;
                dy = -1;
                dz = 0;
                len = 1;
            }
            double f = seg / len;
            c[b] = c[a] + dx * f;
            c[b + 1] = c[a + 1] + dy * f;
            c[b + 2] = c[a + 2] + dz * f;
        }
    }

    /**
     * The two chains for this stack, between the last two ticks: [tassel][point * 3 + axis], in tassel lengths in the
     * staff's frame. Null when nobody nearby holds this stack (the tassels then hang straight).
     */
    public static float[][] pose(ItemStack stack) {
        State s = BY_STACK.get(stack);
        if (s == null) {
            return null;
        }
        float t = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float[][] out = new float[2][POINTS * 3];
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < POINTS * 3; i++) {
                out[k][i] = (float) (s.lastTick[k][i] + (s.cur[k][i] - s.lastTick[k][i]) * t);
            }
        }
        return out;
    }
}
