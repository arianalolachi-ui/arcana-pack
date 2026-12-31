package dev.arcana.bestiary.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.api.Guardians;
import dev.arcana.bestiary.engine.BossMind;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.engine.Toughness.Whose;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.health.EnemyHealth;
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
import net.minecraft.world.phys.AABB;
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
 * /bestiary boss [strength]           hangs the Deepwright up in front of you, asleep
 * /bestiary boss wake                 wakes it
 * /bestiary boss does &lt;what&gt;       makes it do that next: rings, fountain, helper, seekers, slam, cleanse, chase, follow
 * /bestiary guardian [enraged]        sends the guardian of the rest rooms, or the stronger one
 * /enemyhealth, /bosshealth           how much health enemies or bosses have in this world; for everyone
 * /enemyhealth 1.5, /bosshealth 1.5   from 1 to 3 in quarters; only for the host or an operator, also without cheats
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
        healthSetting(dispatcher, "enemyhealth", Whose.ENEMIES);
        healthSetting(dispatcher, "bosshealth", Whose.BOSSES);
        dispatcher.register(Commands.literal("bestiary")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                .then(Commands.literal("list").executes(BestiaryCommands::list))
                .then(Commands.literal("clear").executes(BestiaryCommands::clear))
                .then(Commands.literal("boss").executes(ctx -> boss(ctx, 0))
                        .then(Commands.argument("strength", IntegerArgument.integer(0, 33))
                                .executes(ctx -> boss(ctx, IntegerArgument.getInteger(ctx, "strength"))))
                        .then(Commands.literal("wake").executes(ctx ->
                                BossFight.wake(ctx.getSource().getLevel(), ctx.getSource().getPosition()) ? 1 : 0))
                        .then(Commands.literal("does").then(Commands.argument("what", StringArgument.word())
                                .executes(BestiaryCommands::bossDoes))))
                .then(Commands.literal("guardian").executes(ctx -> guardian(ctx, false))
                        .then(Commands.literal("enraged").executes(ctx -> guardian(ctx, true))))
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

    private static void healthSetting(CommandDispatcher<CommandSourceStack> dispatcher, String name, Whose whose) {
        dispatcher.register(Commands.literal(name).executes(ctx -> showHealthSetting(ctx, whose))
                .then(Commands.argument("times", DoubleArgument.doubleArg(1.0, 3.0)).executes(ctx -> setHealthSetting(ctx, whose))));
    }

    private static int showHealthSetting(CommandContext<CommandSourceStack> ctx, Whose whose) {
        int quarters = EnemyHealth.get(ctx.getSource().getServer(), whose);
        say(ctx, whose.who() + " have " + Toughness.label(quarters) + " health in this world.");
        return quarters;
    }

    /** For the host even without cheats, so this asks who it is and not what they may do with commands. */
    private static int setHealthSetting(CommandContext<CommandSourceStack> ctx, Whose whose) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player != null && !EnemyHealth.mayChange(player)) {
            ctx.getSource().sendFailure(Component.literal("Only the host can change how much health they have."));
            return 0;
        }
        int quarters = Toughness.quarters(DoubleArgument.getDouble(ctx, "times"));
        if (quarters < 0) {
            ctx.getSource().sendFailure(Component.literal("It goes from 1 to 3 in steps of a quarter, such as 1.25."));
            return 0;
        }
        EnemyHealth.set(ctx.getSource().getServer(), whose, quarters);
        return quarters;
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
        int removed = all.size() + BossFight.clear(ctx.getSource().getLevel());
        say(ctx, "Removed " + removed + (removed == 1 ? " enemy" : " enemies"));
        return removed;
    }

    private static int boss(CommandContext<CommandSourceStack> ctx, int strength) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        double yaw = Math.toRadians(player.getYRot());
        BossFight.place(player.level(), player.position().add(-Math.sin(yaw) * 12.0, 7.0, Math.cos(yaw) * 12.0), strength);
        say(ctx, "It hangs there. /bestiary boss wake");
        return 1;
    }

    private static int guardian(CommandContext<CommandSourceStack> ctx, boolean enraged) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        double yaw = Math.toRadians(player.getYRot());
        Guardians.send(player.level(), player.position().add(-Math.sin(yaw) * AHEAD, 2.5, Math.cos(yaw) * AHEAD), enraged);
        return 1;
    }

    private static int bossDoes(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgument.getString(ctx, "what");
        for (BossMind.Phase what : BossMind.Phase.values()) {
            if (what.name().equalsIgnoreCase(name)) {
                List<Deepwright> bosses = ctx.getSource().getLevel().getEntitiesOfClass(Deepwright.class,
                        new AABB(BlockPos.containing(ctx.getSource().getPosition())).inflate(128.0));
                bosses.forEach(b -> b.mind().insist(what));
                return bosses.size();
            }
        }
        ctx.getSource().sendFailure(Component.literal("It can't do " + name));
        return 0;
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
        say(ctx, "Together you have " + Gold.get(player) + " gold");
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
