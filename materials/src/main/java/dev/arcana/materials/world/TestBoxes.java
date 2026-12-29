package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.SimStats;
import dev.arcana.materials.sim.TestBox;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Test rooms ({@code /arcana testbox}) and the measuring run that goes with each: build, hold still for two seconds,
 * let go, and after 30 seconds (or as soon as everything is at rest) report one row for the table in DESIGN 7.
 */
public final class TestBoxes {
    /** Time for clients to draw the new room before anything moves. */
    private static final int HOLD_TICKS = 40;
    private static final int RUN_TICKS = 600;
    private static final String RESULTS = "arcana-materials-results.md";

    private static ServerLevel level;
    private static BoundingBox bounds;
    private static Run run;

    private static final class Run {
        final String name;
        final long startsAt;
        final Consumer<Component> report;
        int fpsReports;
        long fpsSum;
        int fpsLowest = Integer.MAX_VALUE;
        boolean started;

        Run(String name, long startsAt, Consumer<Component> report) {
            this.name = name;
            this.startsAt = startsAt;
            this.report = report;
        }
    }

    private TestBoxes() {
    }

    /**
     * Builds a room, replacing the last one, and starts a run.
     *
     * @param corner lowest corner of the inside, on the near left as seen looking {@code facing}
     * @param facing the way into the room's depth
     * @param report gets the result
     * @return how many blocks changed
     */
    public static int build(ServerLevel in, BlockPos corner, Direction facing, TestBox kind, int size, int depth,
                            Consumer<Component> report) {
        remove();
        Direction across = facing.getClockWise();
        BlockPos near = corner.relative(across, -1).relative(facing, -1).below();
        BlockPos far = corner.relative(across, size).relative(facing, depth).above(size);
        BoundingBox box = BoundingBox.fromCorners(near, far);
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        LevelSim sim = Simulations.of(in);
        int changed = sim.edit(box, (x, y, z, now) -> {
            int dx = x - corner.getX();
            int dz = z - corner.getZ();
            int a = dx * across.getStepX() + dz * across.getStepZ();
            int b = y - corner.getY();
            int c = dx * facing.getStepX() + dz * facing.getStepZ();
            if (b < 0) {
                return stone;
            }
            if (a < 0 || a >= size || b >= size || c < 0 || c >= depth) {
                return glass;
            }
            Material m = kind.cell(a, b, c, size, size, depth);
            return m == Material.EARTH ? stone : ModBlocks.state(m.id());
        });
        sim.keepActive("test box", box);
        sim.hold(HOLD_TICKS);
        level = in;
        bounds = box;
        for (ServerPlayer player : in.players()) {
            Simulations.setHud(player, true); // also makes clients report their frame rate
        }
        String name = String.format(Locale.ROOT, "%s %dx%dx%d", kind.name().toLowerCase(Locale.ROOT), size, size, depth);
        run = new Run(name, in.getGameTime() + HOLD_TICKS, report);
        return changed;
    }

    /** Clears away the current room, contents and all. Returns false if there is none. */
    public static boolean remove() {
        if (bounds == null) {
            return false;
        }
        LevelSim sim = Simulations.of(level);
        if (sim != null) {
            BlockState air = Blocks.AIR.defaultBlockState();
            sim.edit(bounds, (x, y, z, now) -> air);
            sim.keepActive("test box", null);
        }
        stop();
        return true;
    }

    /** Forgets the room without touching the world. */
    static void stop() {
        level = null;
        bounds = null;
        run = null;
    }

    static void clientFps(ServerPlayer player, int fps) {
        if (run != null && run.started && player.level() == level) {
            run.fpsReports++;
            run.fpsSum += fps;
            run.fpsLowest = Math.min(run.fpsLowest, fps);
        }
    }

    static void tick(MinecraftServer server) {
        if (run == null || level.getGameTime() < run.startsAt) {
            return;
        }
        if (!run.started) {
            run.started = true;
            Simulations.stats().reset();
            return;
        }
        SimStats stats = Simulations.stats();
        boolean atRest = Simulations.of(level).sim().asleep();
        if (stats.ticks() < RUN_TICKS && !atRest) {
            return;
        }
        String fps = run.fpsReports == 0 ? "-"
                : String.format(Locale.ROOT, "%d / %d", run.fpsSum / run.fpsReports, run.fpsLowest);
        String row = stats.tableRow(run.name, Simulations.limits(), level.players().size(), fps);
        Consumer<Component> report = run.report;
        String end = atRest ? "at rest" : "still moving";
        run = null;
        Simulations.log("Test box done (" + end + "):\n" + SimStats.TABLE_HEAD + "\n" + row);
        report.accept(Component.literal("Test box done after " + stats.ticks() / 20 + " s (" + end + ").\n"
                + row + "\nSaved to " + save(row)));
    }

    /** Adds the row to a file in the game folder, so nobody has to copy numbers by hand. */
    private static String save(String row) {
        Path file = FabricLoader.getInstance().getGameDir().resolve(RESULTS);
        try {
            if (Files.notExists(file)) {
                Files.writeString(file, SimStats.TABLE_HEAD + "\n");
            }
            Files.writeString(file, row + "\n", StandardOpenOption.APPEND);
            return file.toAbsolutePath().normalize().toString();
        } catch (IOException e) {
            Simulations.log("Could not write " + file + ": " + e);
            return "the log only (could not write " + RESULTS + ")";
        }
    }
}
