package dev.arcana.staves.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffGenerator;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Phase 1 stand-in for the spell-arranging screen. Works on the staff in your main hand.
 *
 * <pre>
 * /staff info                  its stats, mana and the spell in each slot
 * /staff spells                every spell with its mana cost
 * /staff set  &lt;slot&gt; &lt;spell&gt;   put a spell in a slot (1 = first cast)
 * /staff remove &lt;slot&gt;         empty a slot
 * /staff clear                 empty every slot
 * /staff refill                fill the staff's mana and give limited spells all their uses back
 * /staff reset                 go back to the first slot and clear any wait
 * /staff stat &lt;stat&gt; &lt;value&gt;  give this one staff another number (shuffle: 1 or 0); "/staff stat default" goes back
 *                              to its tier's
 * /staff always &lt;spell&gt;       one more spell it casts with every shot, outside the row ("/staff always none" removes them)
 * /staff find &lt;level&gt;         a random staff as found at this depth (1 to 7); add "ordered" for one that never shuffles,
 *                              or "seed &lt;number&gt;" for a certain one
 * /staff skin &lt;name&gt;          change the staff's look to a drawn skin ("default" resets)
 * </pre>
 * Get a staff with /give @s arcana_staves:apprentice_staff (adept_staff, master_staff, archmage_staff, celestial_staff).
 */
public final class StaffCommands {
    // 26.4: custom suggestions must be wrapped in a vanilla CustomSuggestion (a bare lambda is refused on load).
    private static final SuggestionProvider<CommandSourceStack> SPELL_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(Spells.ids(), builder));
    /** Skins the item definitions know (tools/generate_assets.py writes their cases); "default" resets. */
    public static final List<String> SKINS = List.of("default", "vaelen");
    private static final SuggestionProvider<CommandSourceStack> SKIN_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(SKINS, builder));

    private static final List<String> STATS = List.of("capacity", "mana_max", "mana_charge", "cast_delay", "recharge",
            "spread", "spells_per_cast", "shuffle", "speed");
    private static final SuggestionProvider<CommandSourceStack> STAT_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, ctx, builder) -> SuggestionContext.suggest(STATS, builder));

    private record Held(ServerPlayer player, ItemStack stack, StaffItem item) {
    }

    private StaffCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("staff")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR))) // 26.4: must be a vanilla PermissionProviderCheck, not a lambda
                .then(Commands.literal("info").executes(StaffCommands::info))
                .then(Commands.literal("spells").executes(StaffCommands::listSpells))
                .then(Commands.literal("clear").executes(StaffCommands::clear))
                .then(Commands.literal("refill").executes(StaffCommands::refill))
                .then(Commands.literal("reset").executes(StaffCommands::reset))
                .then(Commands.literal("skin")
                        .then(Commands.argument("name", StringArgument.word())
                                .suggests(SKIN_SUGGESTIONS)
                                .executes(StaffCommands::skin)))
                .then(Commands.literal("find")
                        .then(Commands.argument("level", IntegerArgument.integer(1, StaffGenerator.MAX_LEVEL))
                                .executes(ctx -> find(ctx, randomSeed(), false))
                                .then(Commands.literal("ordered").executes(ctx -> find(ctx, randomSeed(), true)))
                                .then(Commands.literal("seed")
                                        .then(Commands.argument("number", IntegerArgument.integer())
                                                .executes(ctx -> find(ctx, IntegerArgument.getInteger(ctx, "number"),
                                                        false))))))
                .then(Commands.literal("always")
                        .then(Commands.literal("none").executes(StaffCommands::noAlwaysCast))
                        .then(Commands.argument("spell", StringArgument.word())
                                .suggests(SPELL_SUGGESTIONS)
                                .executes(StaffCommands::alwaysCast)))
                .then(Commands.literal("stat")
                        .then(Commands.literal("default").executes(StaffCommands::defaultStats))
                        .then(Commands.argument("stat", StringArgument.word())
                                .suggests(STAT_SUGGESTIONS)
                                .then(Commands.argument("value", DoubleArgument.doubleArg())
                                        .executes(StaffCommands::stat))))
                .then(Commands.literal("set")
                        .then(Commands.argument("slot", IntegerArgument.integer(1, StaffStats.MAX_CAPACITY))
                                .then(Commands.argument("spell", StringArgument.word())
                                        .suggests(SPELL_SUGGESTIONS)
                                        .executes(StaffCommands::set))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("slot", IntegerArgument.integer(1, StaffStats.MAX_CAPACITY))
                                .executes(StaffCommands::remove))));
    }

    /** The staff in the player's main hand, or null (after telling the player) if there is none. */
    private static Held held(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof StaffItem item) {
            return new Held(player, stack, item);
        }
        ctx.getSource().sendFailure(Component.literal("Hold a staff in your main hand."));
        return null;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffStats s = StaffStack.stats(h.stack());
        StaffData d = StaffStack.data(h.stack());
        long now = h.player().level().getGameTime();
        StringBuilder sb = new StringBuilder();
        sb.append(h.item().tier().displayName())
                .append(": ").append(s.capacity()).append(" slots, mana ")
                .append(Math.round(d.manaNow(s, now))).append('/').append(Math.round(s.manaMax()))
                .append(" (+").append(Math.round(s.manaChargePerSec())).append("/s), cast delay ")
                .append(s.castDelayTicks()).append("t, recharge ").append(s.rechargeTicks()).append("t, spread ")
                .append(s.spreadDeg()).append(" deg, ").append(s.spellsPerCast()).append(" per cast")
                .append(s.shuffle() ? ", shuffle" : "");
        List<String> ids = d.spells();
        int nextSlot = StaffStack.nextSlot(h.stack());
        for (int i = 0; i < s.capacity(); i++) {
            SpellDef def = i < ids.size() ? Spells.get(ids.get(i)) : null;
            sb.append("\n  ").append(i + 1).append(": ").append(def == null ? "(empty)" : def.displayName())
                    .append(d.usesLeft(i) < 0 ? "" : " (" + d.usesLeft(i) + " of " + def.maxUses() + " uses left)")
                    .append(i == nextSlot ? "   <- next" : "");
        }
        for (SpellDef def : StaffStack.loadout(h.stack()).alwaysCast()) {
            sb.append("\n  always casts ").append(def.displayName());
        }
        long wait = d.readyTick() - now;
        if (wait > 0) {
            sb.append("\n  ready in ").append(wait).append(" ticks");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    /** One number of the held staff. The other numbers stay as they are, also when they came from its tier. */
    private static int stat(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        String name = StringArgument.getString(ctx, "stat");
        double v = DoubleArgument.getDouble(ctx, "value");
        int n = (int) Math.round(v);
        StaffStats s = StaffStack.stats(h.stack());
        StaffStats changed = switch (name) {
            case "capacity" -> s.withCapacity(n);
            case "mana_max" -> s.withMana(v, s.manaChargePerSec());
            case "mana_charge" -> s.withMana(s.manaMax(), v);
            case "cast_delay" -> s.withDelays(n, s.rechargeTicks());
            case "recharge" -> s.withDelays(s.castDelayTicks(), n);
            case "spread" -> s.withSpread(v);
            case "spells_per_cast" -> s.withSpellsPerCast(n);
            case "shuffle" -> s.withShuffle(n != 0);
            case "speed" -> s.withSpeed(v);
            default -> null;
        };
        if (changed == null) {
            ctx.getSource().sendFailure(Component.literal("No stat '" + name + "'. Try " + String.join(", ", STATS)));
            return 0;
        }
        List<String> out = StaffStack.setStats(h.stack(), changed);
        ctx.getSource().sendSuccess(() -> Component.literal("This staff's " + name + " is now "
                + (name.equals("shuffle") ? (changed.shuffle() ? "on" : "off") : Double.toString(v))
                + (out.isEmpty() ? "" : "; no room any more for " + String.join(", ", out))), false);
        return 1;
    }

    private static int randomSeed() {
        return ThreadLocalRandom.current().nextInt(1_000_000);
    }

    /** Gives a staff as found in the world: into the main hand if that is empty. */
    private static int find(CommandContext<CommandSourceStack> ctx, int seed, boolean ordered)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int level = IntegerArgument.getInteger(ctx, "level");
        ItemStack staff = StaffStack.found(seed, level, ordered);
        StaffStats s = StaffStack.stats(staff);
        String text = "Level " + level + ", seed " + seed + ": " + s.capacity() + " slots, mana " + Math.round(s.manaMax())
                + " (+" + Math.round(s.manaChargePerSec()) + "/s), " + (s.shuffle() ? "shuffles" : "in order")
                + (staff.has(DataComponents.RARITY) && staff.getRarity() == Rarity.EPIC ? ", rare" : "");
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        } else {
            player.getInventory().placeItemBackInInventory(staff, Prediction.SERVER_ONLY); // on the ground if it is full
        }
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int alwaysCast(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        String id = StringArgument.getString(ctx, "spell");
        if (!StaffStack.addAlwaysCast(h.stack(), id)) {
            ctx.getSource().sendFailure(Component.literal(Spells.get(id) == null
                    ? "Unknown spell '" + id + "'. Try /staff spells."
                    : "This staff already has " + StaffStack.MAX_ALWAYS_CAST + " always-cast spells."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Always casts " + Spells.get(id).displayName()), false);
        return 1;
    }

    private static int noAlwaysCast(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffStack.setAlwaysCast(h.stack(), List.of());
        ctx.getSource().sendSuccess(() -> Component.literal("No always-cast spells."), false);
        return 1;
    }

    private static int defaultStats(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffStack.setStats(h.stack(), null);
        ctx.getSource().sendSuccess(() -> Component.literal("Back to the stats of its tier."), false);
        return 1;
    }

    private static int listSpells(CommandContext<CommandSourceStack> ctx) {
        StringBuilder sb = new StringBuilder("Spells (id - name - mana):");
        for (SpellDef def : Spells.all()) {
            sb.append("\n  ").append(def.id()).append(" - ").append(def.displayName())
                    .append(" - ").append(def.manaCost())
                    .append(def.limited() ? " - " + def.maxUses() + " uses" : "");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        int slot = IntegerArgument.getInteger(ctx, "slot");
        String id = StringArgument.getString(ctx, "spell");
        int capacity = StaffStack.stats(h.stack()).capacity();
        SpellDef def = Spells.get(id);
        if (slot > capacity) {
            ctx.getSource().sendFailure(Component.literal("This staff only has " + capacity + " slots."));
            return 0;
        }
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown spell '" + id + "'. Try /staff spells."));
            return 0;
        }
        StaffData d = StaffStack.data(h.stack());
        StaffStack.setData(h.stack(), d.withSlot(slot - 1, id, capacity));
        ctx.getSource().sendSuccess(() -> Component.literal("Slot " + slot + ": " + def.displayName()), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        int slot = IntegerArgument.getInteger(ctx, "slot");
        int capacity = StaffStack.stats(h.stack()).capacity();
        if (slot > capacity) {
            ctx.getSource().sendFailure(Component.literal("This staff only has " + capacity + " slots."));
            return 0;
        }
        StaffData d = StaffStack.data(h.stack());
        StaffStack.setData(h.stack(), d.withSlot(slot - 1, "", capacity));
        ctx.getSource().sendSuccess(() -> Component.literal("Slot " + slot + " emptied."), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffData d = StaffStack.data(h.stack());
        StaffStack.setData(h.stack(), d.withSpells(List.of()));
        ctx.getSource().sendSuccess(() -> Component.literal("Staff cleared."), false);
        return 1;
    }

    /**
     * Changes how the staff looks. A skin is a model made from your drawings
     * (tools/drawing_to_model.py); "default" goes back to the tier's own model. The name is stored as
     * the item's custom_model_data string, which the item definition matches (see generate_assets.py).
     * A name that matches no skin simply shows the default model.
     */
    private static int skin(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        // Skin names in the item definitions are lower case; "Vaelen" and "vaelen" are the same skin.
        String name = StringArgument.getString(ctx, "name").toLowerCase(java.util.Locale.ROOT);
        if (name.equals("default")) {
            h.stack().remove(DataComponents.CUSTOM_MODEL_DATA);
            ctx.getSource().sendSuccess(() -> Component.literal("Staff skin reset."), false);
        } else {
            // Checked against the 26.3 jar: CustomModelData(List floats, List flags, List strings, List colors).
            h.stack().set(DataComponents.CUSTOM_MODEL_DATA,
                    new CustomModelData(List.of(), List.of(), List.of(name), List.of()));
            ctx.getSource().sendSuccess(() -> Component.literal("Staff skin: " + name), false);
        }
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffData d = StaffStack.data(h.stack());
        StaffStack.setData(h.stack(), d.reset());
        ctx.getSource().sendSuccess(() -> Component.literal("Staff reset to its first slot."), false);
        return 1;
    }

    private static int refill(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Held h = held(ctx);
        if (h == null) {
            return 0;
        }
        StaffData d = StaffStack.data(h.stack());
        StaffStack.setData(h.stack(), d.withMana(StaffData.FULL, 0L));
        StaffStack.refreshSpells(h.stack());
        ctx.getSource().sendSuccess(() -> Component.literal("Mana and uses refilled."), false);
        return 1;
    }
}
