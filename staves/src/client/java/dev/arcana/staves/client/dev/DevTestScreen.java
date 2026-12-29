package dev.arcana.staves.client.dev;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev-only test menu (dev client only, opened with a key; see {@link DevTools}). Every button runs one or more
 * ordinary commands as the player, exactly as if they were typed in chat, then closes the menu so the chat
 * feedback is visible. The world needs commands allowed (a Creative world has them on).
 *
 * <p>To add a test: add a {@link Action} to one of the columns in {@link #columns()}. Keep labels short and put
 * what to expect in the tooltip.
 */
public final class DevTestScreen extends Screen {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA0A0A0;
    private static final int GOLD = 0xFFFFC857;
    private static final int RED = 0xFFFF6B6B;
    private static final int ROW = 22;
    private static final int GAP = 8;

    /** One button: a label, what it does or what to expect (tooltip), and the commands it runs, in order. */
    private record Action(String label, String tooltip, boolean needsStaff, List<String> commands) {
    }

    private record Column(String title, List<Action> actions) {
    }

    public DevTestScreen() {
        super(Component.literal("Arcana dev tests"));
    }

    private static Action cmd(String label, String tooltip, boolean needsStaff, String... commands) {
        return new Action(label, tooltip, needsStaff, List.of(commands));
    }

    /** A test row for the held staff: empties it, fills slots 1.. with the given spells, refills mana. */
    private static Action row(String label, String expect, String... spells) {
        List<String> commands = new ArrayList<>();
        commands.add("staff clear");
        for (int i = 0; i < spells.length; i++) {
            commands.add("staff set " + (i + 1) + " " + spells[i]);
        }
        commands.add("staff reset");
        commands.add("staff refill");
        return new Action(label, "Row: " + String.join(", ", spells) + "\nExpect: " + expect, true, commands);
    }

    private static List<Column> columns() {
        List<Action> give = new ArrayList<>();
        for (StaffTier tier : StaffTier.values()) {
            give.add(cmd("Give " + tier.displayName(),
                    tier.stats().capacity() + " slots, " + Math.round(tier.stats().manaMax()) + " mana",
                    false, "give @s " + ArcanaStaves.MOD_ID + ":" + tier.itemId()));
        }
        List<Action> rows = List.of(
                row("Modifier last",
                        "a spark, a fire bolt, then a spark again (the damage modifier wraps to slot 1), then a recharge.",
                        "spark_bolt", "fire_bolt", "damage_plus"),
                row("Trigger last",
                        "a spark, a fire bolt, then a trigger bolt that releases a spark where it hits, then a recharge.",
                        "spark_bolt", "fire_bolt", "spark_bolt_trigger"),
                row("Multicast last",
                        "a spark, a fire bolt, then both of them together in one shot, then a recharge.",
                        "spark_bolt", "fire_bolt", "double_spell"),
                row("Lone modifier",
                        "nothing fires and nothing breaks (a spell never draws itself).",
                        "damage_plus"),
                row("Three sparks",
                        "three single sparks at the cast delay, then a recharge pause (plain baseline).",
                        "spark_bolt", "spark_bolt", "spark_bolt"),
                row("Limited uses",
                        "a bomb and a spark in turn, four times; then the bomb is dark in the row and only sparks come.",
                        "bomb", "spark_bolt"),
                cmd("Shuffle on", "The held staff casts in a new random order every pass. The next spell isn't marked.",
                        true, "staff stat shuffle 1"),
                cmd("Shuffle off", "Back to left to right.", true, "staff stat shuffle 0"),
                cmd("Always cast a spark", "Every shot also fires a free spark (up to 4 such spells).", true,
                        "staff always spark_bolt"));
        List<Action> tools = List.of(
                cmd("Find a staff, level 1", "A random staff as found in the first layer.", false, "staff find 1"),
                cmd("Find a staff, level 3", "A random staff as found in the third layer.", false, "staff find 3"),
                cmd("Find a staff, level 6", "A random staff as found deep down.", false, "staff find 6"),
                cmd("Staff info", "Tier stats, mana, each slot and which one is next (in chat).", true, "staff info"),
                cmd("Refill staff", "Fills the held staff's mana and gives limited spells all their uses back.", true, "staff refill"),
                cmd("Back to slot 1", "Sends the staff back to its first slot and clears any wait.", true, "staff reset"),
                cmd("Clear all slots", "Empties every slot of the held staff.", true, "staff clear"),
                cmd("Creative mode", "Switches you to Creative.", false, "gamemode creative"),
                cmd("Spawn target", "A husk 6 blocks ahead that doesn't move (no AI) and doesn't burn in daylight.",
                        false, "summon minecraft:husk ^ ^ ^6 {NoAI:1b,PersistenceRequired:1b}"),
                cmd("Remove targets", "Removes every husk and every dropped item.", false,
                        "kill @e[type=minecraft:husk]", "kill @e[type=minecraft:item]"));
        return List.of(new Column("Get a staff", give), new Column("Load a test row", rows),
                new Column("Staff and world", tools));
    }

    private int top;
    private int colWidth;

    @Override
    protected void init() {
        List<Column> cols = columns();
        colWidth = Math.min(150, (width - 2 * GAP - (cols.size() - 1) * GAP) / cols.size());
        int total = cols.size() * colWidth + (cols.size() - 1) * GAP;
        int left = (width - total) / 2;
        int rows = cols.stream().mapToInt(c -> c.actions().size()).max().orElse(0);
        top = Math.max(32, (height - (rows * ROW + 40)) / 2);
        boolean holding = holdingStaff();
        for (int c = 0; c < cols.size(); c++) {
            int x = left + c * (colWidth + GAP);
            List<Action> actions = cols.get(c).actions();
            for (int r = 0; r < actions.size(); r++) {
                Action a = actions.get(r);
                Button b = Button.builder(Component.literal(a.label()), btn -> run(a))
                        .bounds(x, top + 14 + r * ROW, colWidth, 20)
                        .tooltip(Tooltip.create(Component.literal(
                                a.needsStaff() && !holding ? "Hold a staff in your main hand first.\n\n" + a.tooltip() : a.tooltip())))
                        .build();
                b.active = !a.needsStaff() || holding;
                addRenderableWidget(b);
            }
        }
        addRenderableWidget(Button.builder(Component.literal("Close"), btn -> onClose())
                .bounds(width / 2 - 50, height - 28, 100, 20).build());
    }

    private boolean holdingStaff() {
        return minecraft.player != null && minecraft.player.getMainHandItem().getItem() instanceof StaffItem;
    }

    private void run(Action a) {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) {
            return;
        }
        for (String command : a.commands()) {
            connection.sendCommand(command);
        }
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        // 26.4: the mouse position and frame time come from the extractor, not as arguments.
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, 10, WHITE);
        ItemStack held = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
        if (held.getItem() instanceof StaffItem staff) {
            g.centeredText(font, "Holding: " + staff.tier().displayName(), width / 2, 21, GOLD);
        } else {
            g.centeredText(font, "Not holding a staff: give one, then select it in the hotbar", width / 2, 21, RED);
        }
        List<Column> cols = columns();
        int total = cols.size() * colWidth + (cols.size() - 1) * GAP;
        int left = (width - total) / 2;
        for (int c = 0; c < cols.size(); c++) {
            g.text(font, cols.get(c).title(), left + c * (colWidth + GAP), top + 2, GREY);
        }
        g.centeredText(font, "Each button runs normal commands as you and closes this menu. Results show in chat.",
                width / 2, height - 42, GREY);
    }

    @Override
    public boolean isPauseScreen() {
        // Keep the integrated server running so the commands take effect straight away.
        return false;
    }
}
