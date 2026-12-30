package dev.arcana.world.gametest;

import com.mojang.authlib.GameProfile;
import com.sun.management.OperatingSystemMXBean;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.LayerPlan;
import dev.arcana.world.run.Runs;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the parallel worlds cost a server: {@code ./gradlew :world:runLoadCheck -Parcana.measure}, instead of the long
 * test. The log then has one line per situation, starting with "measure". Nothing is drawn, so this is the server's side.
 */
public class MeasureTest {

    static final boolean ON = Boolean.getBoolean("arcana.measure");
    private static final int VIEW = 10;
    private static final int SETTLE = 300;
    private static final int COUNT = 300;
    private static final int WORLDS = 10;
    /** A real tick is 50 ms long. Shorter ones leave the chunk workers less time, so the numbers err on the high side. */
    private static final long TICK_NANOS = 15_000_000;
    private static final long REAL_TICK_NANOS = 50_000_000;

    private final Map<ServerPlayer, EmbeddedChannel> lines = new HashMap<>();
    private final List<Long> ticks = new ArrayList<>();
    private long tickStart;
    private boolean realTime;
    private long cpuStart;
    private long cleanStart;
    private long worstClean;
    private int chunksBefore;
    private int worstDropped;

    @GameTest(maxTicks = 20_000)
    public void whatParallelWorldsCost(GameTestHelper t) {
        if (!ON) {
            t.succeed();
            return;
        }
        MinecraftServer server = t.getLevel().getServer();
        server.getPlayerList().setViewDistance(VIEW);
        server.getPlayerList().setSimulationDistance(VIEW);
        ServerTickEvents.START_SERVER_TICK.register(s -> {
            cleanStart = cleaned();
            chunksBefore = Runs.level(s).getChunkSource().getLoadedChunksCount();
            tickStart = System.nanoTime();
        });
        ServerTickEvents.END_SERVER_TICK.register(this::endOfTick);
        ServerPlayer ann = join(t, "Ann");
        ServerLevel level = Runs.level(server);
        ServerPlayer[] ben = new ServerPlayer[1];
        int[] walked = {0};
        t.startSequence()
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> {
                    report(level, "nobody in the descent");
                    Runs.start(server);
                    place(ann, 0);
                })
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> {
                    report(level, "one player");
                    ben[0] = join(t, "Ben");
                    place(ben[0], 0);
                })
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> {
                    report(level, "two players in one world");
                    place(ben[0], 5);
                })
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> {
                    report(level, "two players, five worlds apart");
                    server.getPlayerList().remove(ben[0]);
                    lines.remove(ben[0]);
                    realTime = true;
                })
                .thenIdle(2)
                .thenExecute(this::begin)
                // Straight through ten worlds and their walls, 20 blocks a second.
                .thenWaitUntil(() -> {
                    ann.teleportTo(ann.getX() - 1, ann.getY(), ann.getZ());
                    level.getChunkSource().move(ann);
                    t.assertTrue(++walked[0] >= WORLDS * Descent.WORLD_SPACING, "still on the way");
                })
                .thenExecute(() -> {
                    report(level, "one player on the way through " + WORLDS + " worlds");
                    realTime = false;
                })
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> {
                    report(level, "there, " + -Runs.worldOf(ann) + " worlds west");
                    place(ann, 0);
                })
                .thenIdle(SETTLE)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> report(level, "back in the main world"))
                // Minecraft lets go of chunks bit by bit.
                .thenIdle(1500)
                .thenExecute(this::begin)
                .thenIdle(COUNT)
                .thenExecute(() -> report(level, "a while later"))
                .thenSucceed();
    }

    /** Into the middle of the third layer's first big cave, among its enemies. */
    private static void place(ServerPlayer player, int world) {
        LayerPlan.Room room = Runs.plan(player.level().getServer(), world).layer(2).rooms().stream()
                .min(java.util.Comparator.comparingDouble(r -> Math.abs(r.x() - Descent.WIDTH / 2.0))).orElseThrow();
        long start = System.nanoTime();
        Runs.move(player, world, (int) room.x(), room.floor(), (int) room.z());
        long moved = System.nanoTime();
        // The chunks around a player follow once their client says it has arrived, and there is none here.
        player.level().getChunkSource().move(player);
        ArcanaWorld.LOGGER.info(String.format("measure | jump to world %d: %.0f ms until they stand there, %.0f ms to ask for the chunks around",
                world, (moved - start) / 1e6, (System.nanoTime() - moved) / 1e6));
    }

    private ServerPlayer join(GameTestHelper t, String name) {
        MinecraftServer server = t.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(server, t.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        lines.put(player, new EmbeddedChannel(connection));
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().invulnerable = true;
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private void endOfTick(MinecraftServer server) {
        if (tickStart == 0) {
            return; // the server was already in this tick when the measuring began
        }
        long took = System.nanoTime() - tickStart;
        long clean = cleaned() - cleanStart;
        if (ticks.stream().allMatch(n -> n < took)) {
            worstClean = clean;
            worstDropped = chunksBefore - Runs.level(server).getChunkSource().getLoadedChunksCount();
        }
        ticks.add(took);
        // What a client would do: take what is sent, and ask for more chunks.
        lines.forEach((player, line) -> {
            for (Object sent = line.readOutbound(); sent != null; sent = line.readOutbound()) {
                if (sent instanceof ClientboundChunkBatchFinishedPacket) {
                    player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(64));
                }
            }
            player.getAbilities().invulnerable = true;
            player.setHealth(player.getMaxHealth());
            player.setNoGravity(true);
        });
        // A real server lets go of chunks when a tick has time left. This one never thinks it has.
        ServerLevel level = Runs.level(server);
        level.getChunkSource().tick(() -> System.nanoTime() - tickStart < TICK_NANOS, false);
        long rest = (realTime ? REAL_TICK_NANOS : TICK_NANOS) - took;
        if (rest > 0) {
            java.util.concurrent.locks.LockSupport.parkNanos(rest);
        }
    }

    private void begin() {
        // What came before: arriving somewhere, or someone leaving.
        long[] before = ticks.stream().mapToLong(Long::longValue).toArray();
        long worst = Arrays.stream(before).max().orElse(0);
        ArcanaWorld.LOGGER.info(String.format("measure | while settling: %d ticks, %d over 50 ms, worst %.1f ms (number %d, %d ms of it clean-up); chunks put away in the slowest tick: %d",
                before.length, Arrays.stream(before).filter(n -> n > 50_000_000).count(), worst / 1e6, ticks.indexOf(worst),
                worstClean, worstDropped));
        ticks.clear();
        cpuStart = cpu();
    }

    /** Milliseconds the Java memory clean-up has taken so far. */
    private static long cleaned() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> Math.max(0, b.getCollectionTime())).sum();
    }

    private static long cpu() {
        return ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime();
    }

    private void report(ServerLevel level, String what) {
        long cpu = cpu() - cpuStart;
        long[] sorted = ticks.stream().mapToLong(Long::longValue).sorted().toArray();
        double mean = Arrays.stream(sorted).average().orElse(0) / 1e6;
        Set<Integer> with = new HashSet<>();
        level.players().forEach(p -> with.add(Runs.worldOf(p)));
        int enemies = 0;
        int lonely = 0;
        for (Entity e : level.getAllEntities()) {
            enemies += e instanceof ServerPlayer ? 0 : 1;
            lonely += e instanceof ServerPlayer || with.contains(Descent.worldAt(e.getBlockX())) ? 0 : 1;
        }
        java.util.TreeMap<Integer, Integer> where = new java.util.TreeMap<>();
        double farthest = 0;
        int unloaded = 0;
        for (Entity e : level.getAllEntities()) {
            int world = Descent.worldAt(e.getBlockX());
            if (e instanceof ServerPlayer || with.contains(world)) {
                continue;
            }
            where.merge(world, 1, Integer::sum);
            unloaded += level.getChunkSource().hasChunk(e.getBlockX() >> 4, e.getBlockZ() >> 4) ? 0 : 1;
            farthest = Math.max(farthest, level.players().stream()
                    .mapToDouble(p -> Math.max(Math.abs(p.getX() - e.getX()), Math.abs(p.getZ() - e.getZ()))).min().orElse(0));
        }
        ArcanaWorld.LOGGER.info("measure | entities in worlds with nobody: per world {}, farthest {} blocks from a player, {} in chunks that aren't loaded",
                where, (int) farthest, unloaded);
        int far = 0;
        int z = Descent.originZ(Math.max(0, Runs.state(level.getServer()).slot())) >> 4;
        for (int world = -WORLDS - 3; world <= WORLDS + 3; world++) {
            for (int x = 0; !with.contains(world) && x < Descent.WORLD_SPACING >> 4; x++) {
                for (int dz = 0; dz < Descent.DEPTH >> 4; dz++) {
                    far += level.getChunkSource().hasChunk((Descent.originX(world) >> 4) + x, z + dz) ? 1 : 0;
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            System.gc();
        }
        Runtime rt = Runtime.getRuntime();
        ArcanaWorld.LOGGER.info("measure | ticks over 50 ms: {} of {}; the worst was number {}, with {} ms of memory clean-up in it",
                Arrays.stream(sorted).filter(n -> n > 50_000_000).count(), sorted.length,
                ticks.indexOf(sorted[sorted.length - 1]), worstClean);
        ArcanaWorld.LOGGER.info(String.format(
                "measure | %s | tick %.2f ms, 95%% %.2f, 99%% %.2f, worst %.1f | all threads %.1f ms a tick | %d chunks, %d entities, %d layouts | in worlds with nobody in them %d chunks, %d entities | %d MB",
                what, mean, sorted[(int) (sorted.length * 0.95)] / 1e6, sorted[(int) (sorted.length * 0.99)] / 1e6,
                sorted[sorted.length - 1] / 1e6, cpu / 1e6 / sorted.length, level.getChunkSource().getLoadedChunksCount(), enemies,
                Runs.generator(level.getServer()).plansHeld(), far, lonely, (rt.totalMemory() - rt.freeMemory()) >> 20));
        // Asking for the memory took time that isn't the game's.
        cleanStart = cleaned();
        tickStart = System.nanoTime();
    }
}
