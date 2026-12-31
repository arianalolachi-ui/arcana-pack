package dev.arcana.perks.command;

import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.Set;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.state.PerkManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * For testing perks without playing to an altar. Perks belong to everyone in the run.
 *
 * <pre>
 * /perk list                   the perks of the run, and who took them
 * /perk all                    every perk in the game and what it does
 * /perk give &lt;perk&gt; [copies]   take a perk, by the same rules as at an altar
 * /perk remove &lt;perk&gt;          give all copies of a perk back
 * /perk clear                  give everything back
 * /perk altar                  put an altar and a reroll stone in front of you
 * /perk reroll                 reroll the altar near you
 * /perk upcoming               what the next altars will show
 * /perk newrun                 start over: another offer list, no perks for anyone
 * </pre>
 */
public final class PerkCommands {

    private static final SuggestionProvider<CommandSourceStack> PERK_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(Perks.all().stream().map(Perk::id).toList(), builder));
    private static final int ALTAR_DISTANCE = 4;
    private static final int STONE_DISTANCE = 4;
    private static final int UPCOMING = 9;

    private PerkCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("perk")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                .then(Commands.literal("list").executes(PerkCommands::list))
                .then(Commands.literal("all").executes(PerkCommands::all))
                .then(Commands.literal("clear").executes(PerkCommands::clear))
                .then(Commands.literal("altar").executes(PerkCommands::altar))
                .then(Commands.literal("reroll").executes(PerkCommands::reroll))
                .then(Commands.literal("upcoming").executes(PerkCommands::upcoming))
                .then(Commands.literal("newrun").executes(PerkCommands::newRun))
                .then(Commands.literal("remove")
                        .then(Commands.argument("perk", StringArgument.word()).suggests(PERK_SUGGESTIONS)
                                .executes(PerkCommands::remove)))
                .then(Commands.literal("give")
                        .then(Commands.argument("perk", StringArgument.word()).suggests(PERK_SUGGESTIONS)
                                .executes(ctx -> give(ctx, 1))
                                .then(Commands.argument("copies", IntegerArgument.integer(1, 20))
                                        .executes(ctx -> give(ctx, IntegerArgument.getInteger(ctx, "copies")))))));
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static String names(List<Perk> perks) {
        return perks.stream().map(Perk::name).collect(Collectors.joining(", "));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Set<String>> by = new HashMap<>();
        List<String> taken = PerkManager.taken(player);
        for (int i = 0; i < taken.size(); i++) {
            counts.merge(taken.get(i), 1, Integer::sum);
            by.computeIfAbsent(taken.get(i), id -> new LinkedHashSet<>()).add(PerkManager.takenBy(player).get(i).isEmpty() ? "?" : PerkManager.takenBy(player).get(i));
        }
        if (counts.isEmpty()) {
            return say(ctx, "You have no perks.");
        }
        return say(ctx, "Your perks: " + counts.entrySet().stream().map(e -> {
            Perk p = Perks.get(e.getKey());
            return (p == null ? e.getKey() : p.name()) + (e.getValue() > 1 ? " x" + e.getValue() : "")
                    + " (" + String.join(", ", by.get(e.getKey())) + ")";
        }).collect(Collectors.joining(", ")));
    }

    private static int all(CommandContext<CommandSourceStack> ctx) {
        for (Perk p : Perks.all()) {
            say(ctx, p.name() + " (" + p.id() + "): " + p.description() + (p.stacks() ? " Stacks." : ""));
        }
        return Perks.all().size();
    }

    private static int give(CommandContext<CommandSourceStack> ctx, int copies) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String id = StringArgument.getString(ctx, "perk");
        Perk perk = Perks.get(id);
        if (perk == null) {
            return fail(ctx, "There is no perk called " + id + ". /perk all lists them.");
        }
        List<Perk> got = new ArrayList<>();
        for (int i = 0; i < copies; i++) {
            got.addAll(PerkManager.take(player, perk));
        }
        if (got.isEmpty()) {
            return fail(ctx, "There can't be another " + perk.name() + ".");
        }
        say(ctx, "Got " + names(got));
        return got.size();
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgument.getString(ctx, "perk");
        Perk perk = Perks.get(id);
        int copies = perk == null ? 0 : PerkManager.remove(ctx.getSource().getServer(), perk);
        return copies == 0 ? fail(ctx, "You don't have a perk called " + id + ".")
                : say(ctx, "Removed " + perk.name() + (copies > 1 ? " x" + copies : ""));
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PerkManager.clear(ctx.getSource().getServer());
        return say(ctx, "You have no perks any more.");
    }

    private static int altar(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Direction ahead = player.getDirection();
        BlockPos altar = player.blockPosition().relative(ahead, ALTAR_DISTANCE);
        BlockPos stone = altar.relative(ahead.getClockWise(), STONE_DISTANCE);
        if (!level.getBlockState(altar).canBeReplaced() || !level.getBlockState(stone).canBeReplaced()) {
            return fail(ctx, "There isn't enough room in front of you.");
        }
        Direction facing = ahead.getOpposite();
        level.setBlockAndUpdate(altar, PerkBlocks.PERK_ALTAR.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, facing));
        level.setBlockAndUpdate(stone, PerkBlocks.REROLL_STONE.defaultBlockState());
        return say(ctx, "An altar with " + PerkAltars.fill(level, altar, facing).size() + " perks.");
    }

    private static int reroll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return PerkAltars.reroll(player, player.blockPosition());
    }

    private static int upcoming(CommandContext<CommandSourceStack> ctx) {
        PerkRun run = PerkManager.run(ctx.getSource().getServer());
        // On a copy, so that looking doesn't use the list up.
        PerkRun copy = new PerkRun(run.seed(), run.altarNext(), run.rerollNext(), run.rerolls(), run.picks(),
                run.members());
        List<Perk> next = new ArrayList<>();
        while (next.size() < UPCOMING) {
            List<Perk> offer = copy.altarOffer();
            if (offer.isEmpty()) {
                break;
            }
            next.addAll(offer);
        }
        return say(ctx, "Next at the altars: " + names(next) + ". Next reroll price: " + run.rerollPrice());
    }

    private static int newRun(CommandContext<CommandSourceStack> ctx) {
        PerkManager.newRun(ctx.getSource().getServer(), ctx.getSource().getLevel().getRandom().nextLong());
        return say(ctx, "New run: another list of perks, and nobody has any yet.");
    }
}
