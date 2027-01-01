package dev.arcana.materials.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.SimStats;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.sim.TestBox;
import dev.arcana.materials.world.LevelSim;
import dev.arcana.materials.world.SimSettings;
import dev.arcana.materials.world.Pools;
import dev.arcana.materials.world.Shocks;
import dev.arcana.materials.world.Simulations;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.materials.world.TestBoxes;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Commands for testing and measuring the material simulation.
 *
 * <pre>
 * /arcana testbox [size] [layers|sand|water|fire|lava|powder|acid] [depth|cube]   build a room and measure it for 30 s
 * /arcana testbox remove                                              clear the room away
 * /arcana blob &lt;material&gt; [radius]                                     a ball of material where you look
 * /arcana stain &lt;stain&gt; [percent]    splash yourself
 * /arcana stain clean
 * /arcana pool &lt;liquid&gt; [blocks]      pour some out where you look
 * /arcana sim hud                    show or hide the readout
 * /arcana sim stats [reset]          the numbers so far, and the limits in force
 * /arcana sim budget &lt;ms&gt;            time per tick
 * /arcana sim writes &lt;blocks&gt;        block changes per tick
 * /arcana sim adaptive &lt;on|off&gt;      shrink the budget when the server is slow
 * /arcana sim radius &lt;blocks&gt;        how far from players things move
 * /arcana sim pause                  stop or carry on
 * /arcana sim clear                  remove all materials in the radius around you
 * </pre>
 */
public final class ArcanaCommands {
    /** How far in front of the player a test box starts. */
    private static final int BOX_DISTANCE = 4;
    private static final double BLOB_REACH = 48.0;
    private static final int BLOB_RADIUS = 3;
    private static final int POOL_BLOCKS = 100;

    /** Players who discharge all the time, for measuring, and for how many ticks yet. */
    private static final Map<UUID, Integer> SPARKING = new HashMap<>();

    private ArcanaCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("arcana")
                        .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                        .then(testBox())
                        .then(blob())
                        .then(stain())
                        .then(pool())
                        .then(spark())
                        .then(sim())));
        ServerTickEvents.END_SERVER_TICK.register(server -> SPARKING.entrySet().removeIf(e -> {
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player != null) {
                Shocks.near(player.level(), player.position().add(player.getRandom().nextInt(7) - 3, 0,
                        player.getRandom().nextInt(7) - 3), 2, Shocks.STRONG, player);
            }
            return e.setValue(e.getValue() - 1) <= 1;
        }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SPARKING.clear());
    }

    // ------------------------------------------------------------------ testbox

    private static ArgumentBuilder<CommandSourceStack, ?> testBox() {
        var size = Commands.argument("size", IntegerArgument.integer(TestBox.MIN_SIZE, TestBox.MAX_SIZE))
                .executes(ctx -> build(ctx, size(ctx), TestBox.LAYERS, TestBox.DEFAULT_DEPTH));
        for (TestBox kind : TestBox.values()) {
            size.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT))
                    .executes(ctx -> build(ctx, size(ctx), kind, TestBox.DEFAULT_DEPTH))
                    .then(Commands.literal("cube").executes(ctx -> build(ctx, size(ctx), kind, size(ctx))))
                    .then(Commands.argument("depth", IntegerArgument.integer(4, TestBox.MAX_SIZE))
                            .executes(ctx -> build(ctx, size(ctx), kind, IntegerArgument.getInteger(ctx, "depth")))));
        }
        return Commands.literal("testbox")
                .executes(ctx -> build(ctx, TestBox.DEFAULT_SIZE, TestBox.LAYERS, TestBox.DEFAULT_DEPTH))
                .then(Commands.literal("remove").executes(ctx -> {
                    boolean removed = TestBoxes.remove();
                    say(ctx, removed ? "Test box removed." : "There is no test box.");
                    return removed ? 1 : 0;
                }))
                .then(size);
    }

    private static int size(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgument.getInteger(ctx, "size");
    }

    private static int build(CommandContext<CommandSourceStack> ctx, int size, TestBox kind, int depth)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Direction facing = player.getDirection();
        BlockPos corner = player.blockPosition().relative(facing, BOX_DISTANCE)
                .relative(facing.getClockWise(), -size / 2);
        if (corner.getY() - 1 < level.getMinY() || corner.getY() + size > level.getMaxY()) {
            ctx.getSource().sendFailure(Component.literal("Not enough height here for a box of " + size + "."));
            return 0;
        }
        var server = ctx.getSource().getServer();
        UUID id = player.getUUID();
        int changed = TestBoxes.build(level, corner, facing, kind, size, depth, message -> {
            ServerPlayer still = server.getPlayerList().getPlayer(id);
            if (still != null) {
                still.sendSystemMessage(message);
            }
        });
        say(ctx, "Test box: " + kind.name().toLowerCase(Locale.ROOT) + " " + size + "x" + size + "x" + depth + " ("
                + changed + " blocks). It starts in 2 s and reports after at most 30 s; stay near and keep looking at it.");
        return 1;
    }

    // ------------------------------------------------------------------ spark

    /** A discharge into the nearest water or metal, or one every tick for a while. */
    private static ArgumentBuilder<CommandSourceStack, ?> spark() {
        return Commands.literal("spark").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            boolean any = Shocks.near(player.level(), player.position(), 4, Shocks.STRONG, player);
            say(ctx, any ? "A discharge." : "Nothing here conducts.");
            return any ? 1 : 0;
        }).then(Commands.argument("ticks", IntegerArgument.integer(1, 12000)).executes(ctx -> {
            SPARKING.put(ctx.getSource().getPlayerOrException().getUUID(), IntegerArgument.getInteger(ctx, "ticks"));
            say(ctx, "Discharges around you.");
            return 1;
        }));
    }

    // ------------------------------------------------------------------ blob

    private static ArgumentBuilder<CommandSourceStack, ?> blob() {
        var blob = Commands.literal("blob");
        ModBlocks.all().forEach((name, block) -> blob.then(Commands.literal(name)
                .executes(ctx -> blob(ctx, name, BLOB_RADIUS))
                .then(Commands.argument("radius", IntegerArgument.integer(1, 12))
                        .executes(ctx -> blob(ctx, name, IntegerArgument.getInteger(ctx, "radius"))))));
        return blob;
    }

    private static int blob(CommandContext<CommandSourceStack> ctx, String name, int radius)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HitResult hit = player.pick(BLOB_REACH, 1.0F, false);
        BlockPos at = BlockPos.containing(hit.getType() == HitResult.Type.MISS
                ? player.getEyePosition().add(player.getLookAngle().scale(8.0 + radius)) : hit.getLocation());
        if (hit.getType() != HitResult.Type.MISS) {
            at = at.above(radius + 1);
        }
        BlockPos centre = at;
        BlockState state = ModBlocks.all().get(name).defaultBlockState();
        int placed = Simulations.of(player.level()).edit(around(centre, radius), (x, y, z, now) -> {
            double d = centre.distToCenterSqr(x + 0.5, y + 0.5, z + 0.5);
            return now.isAir() && d <= radius * radius + 0.5 ? state : null;
        });
        say(ctx, placed + " blocks of " + name + ".");
        return placed;
    }

    private static BoundingBox around(BlockPos centre, int radius) {
        return BoundingBox.fromCorners(centre.offset(-radius, -radius, -radius), centre.offset(radius, radius, radius));
    }

    // ------------------------------------------------------------------ pool

    private static ArgumentBuilder<CommandSourceStack, ?> pool() {
        var pool = Commands.literal("pool");
        ModBlocks.all().forEach((name, block) -> {
            if (block.material().kind() == Material.Kind.LIQUID) {
                pool.then(Commands.literal(name)
                        .executes(ctx -> pool(ctx, name, POOL_BLOCKS))
                        .then(Commands.argument("blocks", IntegerArgument.integer(1, 2000))
                                .executes(ctx -> pool(ctx, name, IntegerArgument.getInteger(ctx, "blocks")))));
            }
        });
        return pool;
    }

    private static int pool(CommandContext<CommandSourceStack> ctx, String name, int blocks)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HitResult hit = player.pick(BLOB_REACH, 1.0F, false);
        // A little back toward the player: the free block in front of what they look at.
        BlockPos at = BlockPos.containing(hit.getLocation().subtract(player.getLookAngle().scale(0.05)));
        int poured = Pools.pour(player.level(), at, ModBlocks.all().get(name).material(), blocks);
        say(ctx, poured == 0 ? "It would run off here: look into a hollow." : poured + " blocks of " + name + ".");
        return poured;
    }

    // ------------------------------------------------------------------ stain

    private static ArgumentBuilder<CommandSourceStack, ?> stain() {
        var stain = Commands.literal("stain").then(Commands.literal("clean").executes(ctx -> {
            StainEffects.clean(ctx.getSource().getPlayerOrException());
            say(ctx, "Clean.");
            return 1;
        }));
        for (Stain s : Stain.values()) {
            stain.then(Commands.literal(s.id())
                    .executes(ctx -> stain(ctx, s, 100))
                    .then(Commands.argument("percent", IntegerArgument.integer(1, 100))
                            .executes(ctx -> stain(ctx, s, IntegerArgument.getInteger(ctx, "percent")))));
        }
        return stain;
    }

    private static int stain(CommandContext<CommandSourceStack> ctx, Stain s, int percent)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        StainEffects.splash(player, s, percent / 100.0);
        say(ctx, "You are " + Math.round(StainEffects.of(player).cover(s) * 100) + "% " + s.id() + ".");
        return 1;
    }

    // ------------------------------------------------------------------ sim

    private static ArgumentBuilder<CommandSourceStack, ?> sim() {
        SimSettings settings = Simulations.settings();
        return Commands.literal("sim")
                .then(Commands.literal("hud").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    boolean on = !Simulations.hasHud(player);
                    Simulations.setHud(player, on);
                    say(ctx, "Readout " + (on ? "on." : "off."));
                    return 1;
                }))
                .then(Commands.literal("stats").executes(ArcanaCommands::stats)
                        .then(Commands.literal("reset").executes(ctx -> {
                            Simulations.stats().reset();
                            Simulations.of(ctx.getSource().getLevel()).shocks().resetTiming();
                            say(ctx, "Stats start again from now.");
                            return 1;
                        })))
                .then(Commands.literal("budget")
                        .then(Commands.argument("ms", DoubleArgument.doubleArg(0.1, 40.0)).executes(ctx -> {
                            settings.budgetMs = DoubleArgument.getDouble(ctx, "ms");
                            return limits(ctx);
                        })))
                .then(Commands.literal("writes")
                        .then(Commands.argument("blocks", IntegerArgument.integer(64, 1_000_000)).executes(ctx -> {
                            settings.writeCap = IntegerArgument.getInteger(ctx, "blocks");
                            return limits(ctx);
                        })))
                .then(Commands.literal("adaptive")
                        .then(Commands.literal("on").executes(ctx -> adaptive(ctx, true)))
                        .then(Commands.literal("off").executes(ctx -> adaptive(ctx, false))))
                .then(Commands.literal("radius")
                        .then(Commands.argument("blocks", IntegerArgument.integer(8, 128)).executes(ctx -> {
                            settings.radius = IntegerArgument.getInteger(ctx, "blocks");
                            return limits(ctx);
                        })))
                .then(Commands.literal("pause").executes(ctx -> {
                    settings.paused = !settings.paused;
                    say(ctx, settings.paused ? "Simulation paused." : "Simulation running.");
                    return 1;
                }))
                .then(Commands.literal("clear").executes(ArcanaCommands::clear));
    }

    private static int adaptive(CommandContext<CommandSourceStack> ctx, boolean on) {
        Simulations.scale().setEnabled(on);
        return limits(ctx);
    }

    private static int limits(CommandContext<CommandSourceStack> ctx) {
        say(ctx, "Limits per tick: " + Simulations.limits() + "; radius " + Simulations.settings().radius + ".");
        return 1;
    }

    private static int stats(CommandContext<CommandSourceStack> ctx) {
        SimStats s = Simulations.stats();
        LevelSim sim = Simulations.of(ctx.getSource().getLevel());
        say(ctx, String.format(Locale.ROOT, """
                        Over the last %d s (avg / 95%% / worst):
                          server tick %s ms
                          simulation %s ms, world and packets %s ms
                          cells %s
                          block writes %s
                          section packets %s
                          electricity %s
                        Speed %.0f%%. Sections awake %d, in the grid %d.
                        Limits per tick: %s, now at %.0f%%; radius %d.""",
                s.ticks() / 20, times(s.tickMs()), times(s.simMs()), times(s.worldMs()), counts(s.cells()),
                counts(s.writes()), counts(s.packets()), sim.shocks().timing(), s.speed() * 100, sim.sim().awakeSections(),
                sim.sim().trackedSections(), Simulations.limits(), Simulations.scale().scale() * 100,
                Simulations.settings().radius));
        return 1;
    }

    private static String times(SimStats.Summary s) {
        return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", s.avg(), s.p95(), s.max());
    }

    private static String counts(SimStats.Summary s) {
        return String.format(Locale.ROOT, "%.0f / %.0f / %.0f", s.avg(), s.p95(), s.max());
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int cleared = Simulations.of(player.level())
                .clear(around(player.blockPosition(), Simulations.settings().radius));
        say(ctx, "Removed " + cleared + " blocks of material.");
        return cleared;
    }

    private static void say(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
    }
}
