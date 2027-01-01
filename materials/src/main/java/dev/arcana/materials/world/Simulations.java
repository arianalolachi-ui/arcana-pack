package dev.arcana.materials.world;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.network.SimHudPayload;
import dev.arcana.materials.sim.AdaptiveScale;
import dev.arcana.materials.sim.SimStats;
import dev.arcana.materials.sim.TickBudget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One {@link LevelSim} per dimension, the budget they share, and the measurements.
 *
 * <p>Runs at the end of each dimension's tick, inside the server tick, so {@code /tick query} and profilers count it.
 */
public final class Simulations {
    private static final int HUD_EVERY = 20;

    private static final Map<ServerLevel, LevelSim> SIMS = new IdentityHashMap<>();
    private static final SimSettings SETTINGS = new SimSettings();
    private static final AdaptiveScale SCALE = new AdaptiveScale();
    private static final SimStats STATS = new SimStats(SimStats.LONG);
    private static final SimStats LAST_SECOND = new SimStats(20);
    private static final Set<UUID> HUD = new HashSet<>();

    // This server tick so far.
    private static long tickStart;
    private static int busyLevels;
    private static long simNanos;
    private static long worldNanos;
    private static int cells;
    private static int writes;
    private static int sectionsSent;
    private static int packets;
    private static int cellsSent;
    private static int steps;
    private static boolean simulated;

    private Simulations() {
    }

    public static void init() {
        ServerLevelEvents.LOAD.register((server, level) -> SIMS.put(level, new LevelSim(level)));
        ServerLevelEvents.UNLOAD.register((server, level) -> SIMS.remove(level));
        ServerChunkEvents.FULL_CHUNK_STATUS_CHANGE.register((level, chunk, from, to) -> {
            LevelSim sim = SIMS.get(level);
            if (sim != null && from == FullChunkStatus.INACCESSIBLE) {
                sim.chunkAvailable(chunk);
            } else if (sim != null && to == FullChunkStatus.INACCESSIBLE) {
                sim.chunkGone(chunk);
            }
        });
        ServerTickEvents.START_SERVER_TICK.register(Simulations::startTick);
        ServerTickEvents.END_LEVEL_TICK.register(Simulations::tickLevel);
        ServerTickEvents.END_SERVER_TICK.register(Simulations::endTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> SIMS.values().forEach(LevelSim::stopping));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SIMS.clear();
            HUD.clear();
            STATS.reset();
            LAST_SECOND.reset();
            TestBoxes.stop();
        });
    }

    public static LevelSim of(ServerLevel level) {
        return SIMS.get(level);
    }

    public static SimSettings settings() {
        return SETTINGS;
    }

    public static AdaptiveScale scale() {
        return SCALE;
    }

    /** Everything since the last test box started, or since the last reset. */
    public static SimStats stats() {
        return STATS;
    }

    /** From the chunk mixin: the game changed a block. */
    public static void blockChanged(ServerLevel level, BlockPos pos) {
        LevelSim sim = SIMS.get(level);
        if (sim != null && level.getServer().isSameThread()) {
            sim.blockChanged(pos);
        }
    }

    // ------------------------------------------------------------------ ticking

    private static void startTick(MinecraftServer server) {
        tickStart = System.nanoTime();
        SCALE.update(server.getCurrentSmoothedTickTime());
        busyLevels = 0;
        for (LevelSim sim : SIMS.values()) {
            if (sim.hasWork()) {
                busyLevels++;
            }
        }
        simNanos = 0;
        worldNanos = 0;
        cells = 0;
        writes = 0;
        sectionsSent = 0;
        packets = 0;
        cellsSent = 0;
        steps = 0;
        simulated = false;
    }

    private static void tickLevel(ServerLevel level) {
        LevelSim sim = SIMS.get(level);
        if (sim == null) {
            return;
        }
        long t0 = System.nanoTime();
        sim.readWorld(SETTINGS);
        if (!SETTINGS.paused && level.tickRateManager().runsNormally()) {
            sim.shocks().tick();
            Bodies.tick(level, sim);
        }
        long t1 = System.nanoTime();
        if (!SETTINGS.paused && sim.hasWork() && level.tickRateManager().runsNormally()) {
            // Dimensions with something to do share the budget evenly.
            double share = SCALE.scale() / Math.max(1, busyLevels);
            TickBudget budget = new TickBudget(System::nanoTime, (long) (SETTINGS.budgetMs * 1e6 * share),
                    (int) Math.max(64, SETTINGS.cellCap * share), (int) Math.max(64, SETTINGS.writeCap * share));
            int from = sim.sim().steps();
            sim.simulate(budget);
            cells += budget.cells();
            steps = Math.max(steps, sim.sim().steps() - from);
            simulated = true;
        }
        long t2 = System.nanoTime();
        sim.writeWorld(SETTINGS);
        long t3 = System.nanoTime();
        simNanos += t2 - t1;
        worldNanos += t1 - t0 + t3 - t2;
        writes += sim.writes;
        sectionsSent += sim.sectionsSent;
        packets += sim.packets;
        cellsSent += sim.cellsSent;
    }

    private static void endTick(MinecraftServer server) {
        double tickMs = (System.nanoTime() - tickStart) / 1e6;
        SimStats.Tick tick = new SimStats.Tick(simNanos / 1e6, worldNanos / 1e6, tickMs, cells, writes, sectionsSent,
                packets, cellsSent, simulated ? steps : 1);
        STATS.add(tick);
        LAST_SECOND.add(tick);
        TestBoxes.tick(server);
        if (server.getTickCount() % HUD_EVERY == 0) {
            sendHud(server);
        }
    }

    // ------------------------------------------------------------------ readout

    /** Turns the readout on or off for a player. */
    public static void setHud(ServerPlayer player, boolean on) {
        if (on) {
            HUD.add(player.getUUID());
        } else if (HUD.remove(player.getUUID()) && ServerPlayNetworking.canSend(player, SimHudPayload.TYPE)) {
            ServerPlayNetworking.send(player, SimHudPayload.off());
        }
    }

    public static boolean hasHud(ServerPlayer player) {
        return HUD.contains(player.getUUID());
    }

    /** From a client with the readout on, once a second. */
    public static void clientFps(ServerPlayer player, int fps) {
        TestBoxes.clientFps(player, fps);
    }

    private static void sendHud(MinecraftServer server) {
        if (HUD.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            LevelSim sim = SIMS.get(player.level());
            if (sim != null && HUD.contains(player.getUUID())
                    && ServerPlayNetworking.canSend(player, SimHudPayload.TYPE)) {
                ServerPlayNetworking.send(player, readout(sim));
            }
        }
    }

    private static SimHudPayload readout(LevelSim sim) {
        SimStats s = LAST_SECOND;
        double scale = SCALE.scale();
        return new SimHudPayload(true, status(sim), (float) s.simMs().avg(), (float) s.simMs().max(),
                (float) s.worldMs().avg(), (float) s.worldMs().max(), (float) s.tickMs().avg(),
                (float) s.tickMs().max(), (float) (SETTINGS.budgetMs * scale), (float) scale, (float) s.speed(),
                (int) s.cells().avg(), (int) s.writes().avg(), (int) (SETTINGS.writeCap * scale),
                sim.sim().awakeSections(), sim.sim().trackedSections(), (int) Math.round(s.sectionsSent().avg()),
                (int) Math.round(s.packets().avg()), (int) s.cellsSent().avg());
    }

    private static String status(LevelSim sim) {
        if (SETTINGS.paused) {
            return "paused";
        }
        if (sim.holding()) {
            return "starting";
        }
        return sim.sim().asleep() ? "at rest" : "running";
    }

    /** The limits in force, for the stats and the table of a test box run. */
    public static String limits() {
        return String.format(Locale.ROOT, "%s ms, %d writes%s", trim(SETTINGS.budgetMs), SETTINGS.writeCap,
                SCALE.enabled() ? "" : ", not adaptive");
    }

    static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    static void log(String line) {
        ArcanaMaterials.LOGGER.info(line);
    }
}
