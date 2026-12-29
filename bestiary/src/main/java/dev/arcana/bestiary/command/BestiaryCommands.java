package dev.arcana.bestiary.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * For testing enemies, which nothing spawns yet.
 *
 * <pre>
 * /bestiary list                      every enemy and its numbers
 * /bestiary spawn &lt;enemy&gt; [count]     in front of you, facing you
 * /bestiary spawn all                 one of each, side by side
 * /bestiary clear                     removes every enemy of the pack from this world
 * /bestiary health &lt;points&gt;           sets your health
 * /bestiary gold &lt;amount&gt;             gives you gold
 * /bestiary drop &lt;amount&gt;             drops gold in front of you, as a kill would
 * </pre>
 */
public final class BestiaryCommands {

    private static final String ALL = "all";
    private static final SuggestionProvider<CommandSourceStack> ENEMY_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> {
                List<String> names = new ArrayList<>(List.of(ALL));
                for (EnemyType kind : EnemyType.values()) {
                    names.add(kind.id());
                }
                return SuggestionContext.suggest(names, builder);
            });
    private static final int MAX_COUNT = 20;
    private static final double AHEAD = 7.0;
    private static final double APART = 1.8;

    private BestiaryCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bestiary")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                .then(Commands.literal("list").executes(BestiaryCommands::list))
                .then(Commands.literal("clear").executes(BestiaryCommands::clear))
                .then(Commands.literal("health")
                        .then(Commands.argument("points", IntegerArgument.integer(1)).executes(BestiaryCommands::health)))
                .then(Commands.literal("gold")
                        .then(Commands.argument("amount", IntegerArgument.integer(1)).executes(BestiaryCommands::gold)))
                .then(Commands.literal("drop")
                        .then(Commands.argument("amount", IntegerArgument.integer(10, 1_000_000)).executes(BestiaryCommands::drop)))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("enemy", StringArgument.word()).suggests(ENEMY_SUGGESTIONS)
                                .executes(ctx -> spawn(ctx, 1))
                                .then(Commands.argument("count", IntegerArgument.integer(1, MAX_COUNT))
                                        .executes(ctx -> spawn(ctx, IntegerArgument.getInteger(ctx, "count")))))));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        for (EnemyType kind : EnemyType.values()) {
            say(ctx, kind.displayName() + " (" + kind.id() + "): " + Math.round(kind.stats().maxHealth()) + " health, sees "
                    + Math.round(kind.stats().sightRange()) + " blocks");
        }
        return EnemyType.values().length;
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "enemy");
        List<EnemyType> kinds = new ArrayList<>();
        for (EnemyType kind : EnemyType.values()) {
            if (name.equals(ALL) || name.equals(kind.id())) {
                kinds.add(kind);
            }
        }
        if (kinds.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("No enemy is called " + name + ". Try /bestiary list."));
            return 0;
        }
        int total = kinds.size() * count;
        double yaw = Math.toRadians(player.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
        int made = 0;
        for (int i = 0; i < total; i++) {
            Vec3 at = player.position().add(ahead.scale(AHEAD)).add(right.scale((i - (total - 1) / 2.0) * APART));
            if (put(player.level(), kinds.get(i % kinds.size()), at, player.getYRot() + 180.0f) != null) {
                made++;
            }
        }
        say(ctx, "Spawned " + made + (made == 1 ? " enemy" : " enemies"));
        return made;
    }

    /** One enemy near a spot: on the ground there if the spot is inside something. */
    private static ArcanaEnemy put(ServerLevel level, EnemyType kind, Vec3 at, float yaw) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(level, EntitySpawnReason.COMMAND);
        if (enemy == null) {
            return null;
        }
        enemy.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        if (!level.noCollision(enemy)) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
            enemy.snapTo(at.x, top.getY(), at.z, yaw, 0.0f);
        }
        enemy.setYHeadRot(yaw);
        enemy.setYBodyRot(yaw);
        return level.addFreshEntity(enemy) ? enemy : null;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        List<ArcanaEnemy> all = new ArrayList<>();
        ctx.getSource().getLevel().getAllEntities().forEach(e -> {
            if (e instanceof ArcanaEnemy enemy) {
                all.add(enemy);
            }
        });
        all.forEach(ArcanaEnemy::discard);
        say(ctx, "Removed " + all.size() + (all.size() == 1 ? " enemy" : " enemies"));
        return all.size();
    }

    private static int health(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        player.setHealth(IntegerArgument.getInteger(ctx, "points"));
        say(ctx, "Health is now " + Math.round(player.getHealth()));
        return 1;
    }

    private static int gold(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Gold.add(player, IntegerArgument.getInteger(ctx, "amount"));
        say(ctx, "You have " + Gold.get(player) + " gold");
        return 1;
    }

    private static int drop(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        GoldNugget.drop(player.level(), player.position().add(look.scale(3.0)).add(0.0, 1.0, 0.0),
                IntegerArgument.getInteger(ctx, "amount"));
        return 1;
    }

    private static void say(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
    }
}
