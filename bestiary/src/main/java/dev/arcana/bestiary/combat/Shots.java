package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.Herd;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * All enemy shots in the air, advanced once a server tick. Each player nearby gets one small packet a tick saying where
 * they are ({@link ShotsPayload}); the client draws them.
 */
public final class Shots {

    /** The most in the air at once in all worlds. An enemy that fires beyond it fires a blank. */
    public static final int MAX_SHOTS = 200;

    private static final List<FlyingShot> SHOTS = new ArrayList<>();
    /** Players whose screen still shows shots. */
    private static final Set<UUID> SHOWN = new HashSet<>();
    private static final SplittableRandom RANDOM = new SplittableRandom();
    private static int nextId;

    private Shots() {
    }

    public static void init() {
        ShotsPayload.init();
        ServerTickEvents.END_SERVER_TICK.register(Shots::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SHOTS.clear();
            SHOWN.clear();
            RainClouds.clear();
        });
    }

    /**
     * Fires one shot from {@code from} at {@code at}, with the shot's own spread. Returns false if there are too many in
     * the air.
     */
    public static boolean fire(Entity shooter, EnemyShot kind, Vec3 from, Vec3 at) {
        return fire(shooter, kind, from, at, 1.0);
    }

    /** One that does {@code factor} times its damage. A player's (one sent back) never hurts players. */
    public static boolean fire(Entity shooter, EnemyShot kind, Vec3 from, Vec3 at, double factor) {
        if (SHOTS.size() >= MAX_SHOTS || !(shooter.level() instanceof ServerLevel level)) {
            return false;
        }
        EnemyShot.Velocity v = kind.launch(at.x - from.x, at.y - from.y, at.z - from.z, RANDOM);
        SHOTS.add(new FlyingShot(nextId++, level, kind, shooter, herdOf(shooter), from, new Vec3(v.x(), v.y(), v.z()),
                factor));
        return true;
    }

    /** One that leaves with a velocity of its own, in blocks per tick. */
    public static boolean launch(Entity shooter, EnemyShot kind, Vec3 from, Vec3 velocity) {
        if (SHOTS.size() >= MAX_SHOTS || !(shooter.level() instanceof ServerLevel level)) {
            return false;
        }
        SHOTS.add(new FlyingShot(nextId++, level, kind, shooter, herdOf(shooter), from, velocity, 1.0));
        return true;
    }

    /** Sets off a shot on the spot, as what is left of {@code source}. */
    public static void burst(ServerLevel level, Entity source, EnemyShot kind, Vec3 at) {
        new FlyingShot(-1, level, kind, source, herdOf(source), at, Vec3.ZERO, 1.0).end();
    }

    /** How many are in the air in this world. */
    public static int count(ServerLevel level) {
        return (int) SHOTS.stream().filter(s -> s.level == level).count();
    }

    /** Every shot in the air within {@code radius} of {@code at}. */
    public static List<AirShot> near(ServerLevel level, Vec3 at, double radius) {
        return SHOTS.stream().filter(s -> s.level == level && !s.isStopped() && s.pos().distanceToSqr(at) <= radius * radius)
                .map(s -> (AirShot) s).toList();
    }

    /** Takes every shot of these shooters out of the air, with no blast. */
    public static void stop(ServerLevel level, Predicate<Entity> shooters) {
        SHOTS.stream().filter(s -> s.level == level && shooters.test(s.shooter())).forEach(FlyingShot::stop);
    }

    /** A kick sends every bomb within {@code radius} of {@code foot} flying. Returns true if there was one. */
    public static boolean kick(ServerLevel level, Vec3 foot, double radius, Vec3 velocity) {
        boolean any = false;
        for (FlyingShot shot : SHOTS) {
            any |= shot.kick(level, foot, radius, velocity);
        }
        return any;
    }

    /** Whether two of them are on the same side: players and their friends, or one herd. Their shots pass each other. */
    public static boolean sameSide(Entity a, Entity b) {
        Herd one = a instanceof Player ? Herd.FRIENDS : herdOf(a);
        return one != null && one == (b instanceof Player ? Herd.FRIENDS : herdOf(b));
    }

    /** The herd of an enemy of ours, or null for anything else. */
    static Herd herdOf(Entity entity) {
        return entity instanceof HerdMember member ? member.herd() : null;
    }

    private static void tick(MinecraftServer server) {
        // Over a copy: whatever a hit sets off may fire at once, and that shot waits for the next tick.
        Set<FlyingShot> over = new HashSet<>();
        for (FlyingShot shot : List.copyOf(SHOTS)) {
            if (shot.tick()) {
                over.add(shot);
            }
        }
        SHOTS.removeAll(over);
        RainClouds.tick();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            show(player);
        }
    }

    private static void show(ServerPlayer player) {
        List<ShotsPayload.Seen> near = new ArrayList<>();
        for (FlyingShot shot : SHOTS) {
            if (shot.level == player.level() && player.position().distanceToSqr(shot.pos()) <= ShotsPayload.RANGE_SQR) {
                near.add(new ShotsPayload.Seen(shot.id, shot.kind, shot.pos()));
            }
        }
        // One empty packet clears the screen, then silence.
        if (near.isEmpty() ? SHOWN.remove(player.getUUID()) : (SHOWN.add(player.getUUID()) || true)) {
            ShotsPayload.send(player, near);
        }
    }
}
