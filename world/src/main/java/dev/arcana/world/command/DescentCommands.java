package dev.arcana.world.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.EnemyTable;
import dev.arcana.world.engine.LayerPlan;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.run.Ending;
import dev.arcana.world.run.Fallen;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

import java.util.Arrays;
import java.util.function.ToIntFunction;

/**
 * <pre>
 * /descent new              start a new run with everyone online: new caves, new perks, empty pockets
 * /descent join             go to the current run: its start, or the last rest room anyone reached
 * /descent info             seed and progress of the run
 * For testing:
 * /descent world &lt;n&gt;        to the same layer of a parallel world: 0 is the main one, -1 the first to the west
 *                           (layer, portal, enemy, staff and heart then go by the world you are in)
 * /descent layer &lt;n&gt;        to the top of a layer (1 is the first)
 * /descent portal &lt;n&gt;       beside a layer's way down
 * /descent rest &lt;n&gt;         into the rest room below a layer; with a place after it, to that part of the room:
 *                           pools, pedestal, stone, shop, altar, perks, reroll, foot, ledge, shaft, chamber
 * /descent enemy &lt;n&gt;        a few blocks from the first enemies of a layer
 * /descent staff &lt;n&gt;        beside the first staff lying in a layer
 * /descent flask &lt;n&gt;        beside the first flask lying in a layer
 * /descent find &lt;enemy&gt;     a few blocks from where such an enemy waits, in the main world or one to the right
 * /descent heart &lt;n&gt;        beside the first heart lying in a layer
 * /descent bottom           onto the bridge below the last rest room
 * /descent wake             what the Waking Stone does, from anywhere
 * </pre>
 */
public final class DescentCommands {

    private static final int FIND_WORLDS = 20;
    private static final SuggestionProvider<CommandSourceStack> ENEMIES = SuggestionProviders.serverOnly((server, ctx, builder) ->
            SuggestionContext.suggest(Arrays.stream(EnemyType.values()).map(EnemyType::id).toList(), builder));

    private DescentCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("descent")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                .then(Commands.literal("new").executes(DescentCommands::startNew))
                .then(Commands.literal("join").executes(DescentCommands::join))
                .then(Commands.literal("info").executes(DescentCommands::info))
                .then(Commands.literal("wake").executes(DescentCommands::wake))
                .then(Commands.literal("world").then(Commands.argument("number", IntegerArgument.integer(-1000, 1000))
                        .executes(DescentCommands::toWorld)))
                .then(Commands.literal("layer").then(number().executes(ctx -> go(ctx, DescentCommands::toLayer))))
                .then(Commands.literal("portal").then(number().executes(ctx -> go(ctx, DescentCommands::toPortal))))
                .then(Commands.literal("rest").then(restRoom()))
                .then(Commands.literal("staff").then(number().executes(ctx -> go(ctx, DescentCommands::toStaff))))
                .then(Commands.literal("heart").then(number().executes(ctx -> go(ctx, DescentCommands::toHeart))))
                .then(Commands.literal("flask").then(number().executes(ctx -> go(ctx, DescentCommands::toFlask))))
                .then(Commands.literal("find").then(Commands.argument("enemy", StringArgument.word())
                        .suggests(ENEMIES)
                        .executes(DescentCommands::find)))
                .then(Commands.literal("bottom").executes(ctx -> {
                    Ending.toBridge(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("enemy").then(number().executes(ctx -> go(ctx, DescentCommands::toEnemy)))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> number() {
        return Commands.argument("number", IntegerArgument.integer(1, Descent.LAYERS));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> restRoom() {
        var rest = number().executes(ctx -> go(ctx, Runs::toRest));
        for (Place place : Place.values()) {
            rest.then(Commands.literal(place.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx -> go(ctx, (player, index) -> {
                Runs.toRest(player, index);
                if (!Runs.state(player.level().getServer()).isClosed(Descent.MAIN_WORLD, index)) {
                    Runs.move(player, place.x, place.y.applyAsInt(new RestRoom(index)), place.z);
                }
            })));
        }
        return rest;
    }

    /** Parts of a rest room, for looking at them. */
    private enum Place {
        POOLS(51, RestRoom::floor, RestRoom.MID_Z), PEDESTAL(RestRoom.HEART_X - 1, RestRoom::pedestalY, RestRoom.MID_Z + 2),
        STONE(RestRoom.WAKE_X, RestRoom::pedestalY, RestRoom.WAKE_Z + 2), SHOP(84, RestRoom::shopFloor, RestRoom.Z0 + 9),
        ALTAR(100, RestRoom::altarFloor, RestRoom.MID_Z), PERKS(RestRoom.ALTAR_X - 2, RestRoom::altarY, RestRoom.MID_Z),
        REROLL(RestRoom.REROLL_X, RestRoom::rerollY, RestRoom.MID_Z + 2), FOOT(RestRoom.WAY_X0 + 1, RestRoom::altarFloor, RestRoom.MID_Z),
        LEDGE(RestRoom.LEDGE_X0, RestRoom::ledgeY, RestRoom.MID_Z), SHAFT(RestRoom.SHAFT_X0 + 2, RestRoom::floor, RestRoom.MID_Z),
        CHAMBER(RestRoom.CRYSTAL_X - 2, room -> room.crystalY() - 1, RestRoom.MID_Z);

        private final int x;
        private final ToIntFunction<RestRoom> y;
        private final int z;

        Place(int x, ToIntFunction<RestRoom> y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private interface Trip {
        void go(ServerPlayer player, int index);
    }

    private static int go(CommandContext<CommandSourceStack> ctx, Trip trip) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!Runs.active(ctx.getSource().getServer())) {
            ctx.getSource().sendFailure(Component.literal("There is no run yet: /descent new"));
            return 0;
        }
        trip.go(player, IntegerArgumentType.getInteger(ctx, "number") - 1);
        return 1;
    }

    private static int toWorld(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!Runs.active(ctx.getSource().getServer())) {
            ctx.getSource().sendFailure(Component.literal("There is no run yet: /descent new"));
            return 0;
        }
        int layer = 0;
        while (layer < Descent.LAYERS - 1 && player.getY() < Descent.restBottom(layer)) {
            layer++;
        }
        toLayer(player, IntegerArgumentType.getInteger(ctx, "number"), layer);
        return 1;
    }

    private static void toLayer(ServerPlayer player, int index) {
        toLayer(player, Runs.worldOf(player), index);
    }

    private static void toLayer(ServerPlayer player, int world, int index) {
        LayerPlan layer = Runs.plan(player.level().getServer(), world).layer(index);
        Runs.move(player, world, layer.entranceX(), Descent.layerTop(index) - 3, Descent.DEPTH / 2);
        Runs.lookAround(player);
    }

    private static void toPortal(ServerPlayer player, int index) {
        Spot portal = Runs.plan(player.level().getServer(), Runs.worldOf(player)).layer(index).portals().getFirst();
        Runs.move(player, Runs.worldOf(player), portal.x() - 2, portal.y(), portal.z());
    }

    private static void toStaff(ServerPlayer player, int index) {
        Runs.plan(player.level().getServer(), Runs.worldOf(player)).layer(index).spots().stream()
                .filter(s -> s.kind() == Spot.Kind.STAFF).findFirst()
                .ifPresent(s -> Runs.move(player, Runs.worldOf(player), s.x() - 2, s.y() - 1, s.z()));
    }

    private static void toHeart(ServerPlayer player, int index) {
        Runs.plan(player.level().getServer(), Runs.worldOf(player)).layer(index).spots().stream()
                .filter(s -> s.kind() == Spot.Kind.HEART).findFirst()
                .ifPresentOrElse(s -> Runs.move(player, Runs.worldOf(player), s.x() - 3, s.y(), s.z()),
                        () -> player.sendSystemMessage(Component.literal("There is no heart in this layer.")));
    }

    private static void toFlask(ServerPlayer player, int index) {
        Runs.plan(player.level().getServer(), Runs.worldOf(player)).layer(index).spots().stream()
                .filter(s -> s.kind() == Spot.Kind.FLASK).findFirst()
                .ifPresentOrElse(s -> Runs.move(player, Runs.worldOf(player), s.x() - 2, s.y() - 1, s.z()),
                        () -> player.sendSystemMessage(Component.literal("There is no flask in this layer.")));
    }

    /** Up to four blocks from a spot, where there is room to stand and nothing in between. */
    private static void beside(ServerPlayer player, int world, int index, Spot s) {
        LayerPlan layer = Runs.plan(player.level().getServer(), world).layer(index);
        int[] best = {0, 0};
        int far = 0;
        for (int[] way : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            int free = 0;
            while (free < 4 && layer.open(s.x() + way[0] * (free + 1), s.y(), s.z() + way[1] * (free + 1))
                    && layer.open(s.x() + way[0] * (free + 1), s.y() + 1, s.z() + way[1] * (free + 1))) {
                free++;
            }
            if (free > far) {
                far = free;
                best = way;
            }
        }
        Runs.move(player, world, s.x() + best[0] * far, s.y(), s.z() + best[1] * far);
    }

    /** To the nearest place where this enemy waits: in the main world, or else in one to the right. */
    private static int find(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        MinecraftServer server = ctx.getSource().getServer();
        String id = StringArgumentType.getString(ctx, "enemy");
        if (!Runs.active(server)) {
            ctx.getSource().sendFailure(Component.literal("There is no run yet: /descent new"));
            return 0;
        }
        for (int world = Descent.MAIN_WORLD; world < FIND_WORLDS; world++) {
            for (int i = 0; i < Descent.LAYERS; i++) {
                for (Spot s : Runs.plan(server, world).layer(i).spots()) {
                    EnemyTable.Group group = EnemyTable.at(i, s);
                    if (group != null && group.type().id().equals(id)) {
                        beside(player, world, i, s);
                        return i + 1;
                    }
                }
            }
        }
        ctx.getSource().sendFailure(Component.literal("No " + id + " in the first " + FIND_WORLDS + " worlds."));
        return 0;
    }

    private static void toEnemy(ServerPlayer player, int index) {
        Runs.plan(player.level().getServer(), Runs.worldOf(player)).layer(index).spots().stream()
                .filter(s -> EnemyTable.at(index, s) != null).findFirst()
                .ifPresent(s -> beside(player, Runs.worldOf(player), index, s));
    }

    private static int startNew(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (Runs.level(server) == null) {
            ctx.getSource().sendFailure(Component.literal("This world was made without the descent. Make a new world."));
            return 0;
        }
        Runs.start(server);
        return info(ctx);
    }

    private static int join(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!Runs.active(ctx.getSource().getServer())) {
            ctx.getSource().sendFailure(Component.literal("There is no run yet: /descent new"));
            return 0;
        }
        Runs.toLastStop(player);
        return 1;
    }

    private static int wake(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return Fallen.wakeAll(player, player.blockPosition());
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (!Runs.active(server)) {
            ctx.getSource().sendFailure(Component.literal("There is no run yet: /descent new"));
            return 0;
        }
        RunState state = Runs.state(server);
        ctx.getSource().sendSuccess(() -> Component.literal("Run " + (state.slot() + 1) + ", seed "
                + Runs.plan(server).seed() + ". Rest rooms reached: " + (state.deepest() + 1) + "."), false);
        return 1;
    }
}
