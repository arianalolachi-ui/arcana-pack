package dev.arcana.staves.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.RowChange;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.TriggerKind;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.SetStaffSpellsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The staff screen, laid out like a Noita wand panel: the held staff's stats on the left, its row of spell
 * slots on the right with the spells it always casts below them, and the player's own loose spells at the bottom
 * ({@link SpellBag}). In Creative, and wherever spells are free, every spell there is takes their place
 * ({@link SpellPicker}: a tab for each kind, a search box and a scroll bar).
 *
 * <p>Click a spell to pick it up and click a slot to drop it there, or drag it straight on. Picking up a spell
 * from a slot and dropping it on another slot moves it (swapping with what was there). Dropping it anywhere
 * else takes it off the staff, and so does a right-click: it goes back to the loose spells. Every change is made here
 * and sent to the server at once ({@link SetStaffSpellsPayload}), which checks it; the staff then starts from its
 * first slot.
 */
public final class StaffScreen extends Screen {

    static final int S = 20;      // tile size
    static final int PITCH = 22;  // tile size plus gap
    private static final int STATS_W = 128;
    private static final int MAX_ROW = 13; // two lines for the biggest staff

    static final int WHITE = 0xFFFFFFFF;
    static final int GREY = 0xFFA8A8A8;
    private static final int GOLD = 0xFFFFC857;
    private static final int RED = 0xFFFF6B6B;
    private static final int SPENT = 0xB0000000;
    private static final int PANEL = 0xC0101018;
    static final int SLOT_BG = 0xFF2A2A36;
    static final int SLOT_EDGE = 0xFF6A6A80;

    private final KeyMapping openKey;
    private SpellPicker picker;
    private EditBox search;
    private final SpellBag bag = new SpellBag();

    /**
     * What is in a slot.
     *
     * @param id   the spell, "" for an empty slot
     * @param from where it is: see {@link RowChange}
     * @param uses uses left, or SpellDef.UNLIMITED
     */
    private record Slot(String id, int from, int uses) {
        static final Slot EMPTY = new Slot("", RowChange.FRESH, SpellDef.UNLIMITED);

        boolean isEmpty() {
            return id.isEmpty();
        }
    }

    private Slot held; // spell on the cursor, or null; until it is dropped it stays where it is
    private double pressX;
    private double pressY;

    /** Whether every spell is free here, and how many slots the staff has: what the layout was made for. */
    private boolean free;
    private int laidOut;

    // Layout, worked out in init().
    private int left;
    private int top;
    private int rowX;
    private int rowY;
    private int rowCols;
    private int alwaysY;
    private int panelW;
    private int panelH;

    public StaffScreen(KeyMapping openKey) {
        super(Component.literal("Staff"));
        this.openKey = openKey;
    }

    private ItemStack staffStack() {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
    }

    private StaffItem staff() {
        return staffStack().getItem() instanceof StaffItem s ? s : null;
    }

    private int capacity() {
        return staff() == null ? 0 : StaffStack.stats(staffStack()).capacity();
    }

    @Override
    protected void init() {
        StaffItem s = staff();
        if (s == null) {
            onClose();
            return;
        }
        free = SpellStock.free(minecraft.player);
        laidOut = capacity();
        // Narrow windows get fewer slots per line, low ones fewer lines of spells.
        rowCols = Math.clamp((width - 8 - STATS_W - 28) / PITCH, 4, MAX_ROW);
        int rowLines = (capacity() + rowCols - 1) / rowCols;
        panelW = STATS_W + 28 + rowCols * PITCH;
        int statsH = 8 * 11 + 4;
        int rowH = 14 + rowLines * PITCH + (StaffStack.alwaysCast(staffStack()).isEmpty() ? 0 : 16 + PITCH);
        int upperH = Math.max(statsH, rowH);
        if (picker == null) {
            picker = new SpellPicker(font);
        }
        int listW = panelW - 16;
        int restH = 26 + upperH + 6 + 18 + (free ? picker.headerLines(listW) * SpellPicker.LINE + 2 : SpellBag.height(listW));
        int listLines = free ? Math.clamp((height - 8 - restH) / PITCH, 1, SpellPicker.allLines(listW)) : 0;
        panelH = restH + listLines * PITCH;
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH) / 2);
        rowX = left + 8 + STATS_W + 12;
        rowY = top + 26 + 14;
        alwaysY = rowY + rowLines * PITCH + 14;
        int listY = top + 26 + upperH + 6;
        search = null;
        if (free) {
            search = addWidget(picker.place(left + 8, listY, listW, listLines));
        } else {
            bag.place(left + 8, listY, listW);
        }
    }

    // ---- hit testing ----

    private int slotAt(double x, double y) {
        for (int i = 0; i < capacity(); i++) {
            int sx = rowX + (i % rowCols) * PITCH;
            int sy = rowY + (i / rowCols) * PITCH;
            if (x >= sx && x < sx + S && y >= sy && y < sy + S) {
                return i;
            }
        }
        return -1;
    }

    /** Index of the always-cast spell under the mouse, or -1. */
    private int alwaysAt(double x, double y) {
        int i = (int) Math.floor((x - rowX) / PITCH);
        boolean over = y >= alwaysY && y < alwaysY + S && x >= rowX && x < rowX + i * PITCH + S;
        return over && i < alwaysCast().size() ? i : -1;
    }

    private List<SpellDef> alwaysCast() {
        return Spells.deck(StaffStack.alwaysCast(staffStack()));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (free) {
            picker.scrollBy(dy);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return free && picker.drag(event.y()) || super.mouseDragged(event, dx, dy);
    }

    // ---- editing ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        int slot = slotAt(x, y);
        if (search != null && search.isMouseOver(x, y)) {
            return super.mouseClicked(event, doubleClick);
        }
        setFocused(null);
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && free && picker.click(x, y)) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && held == null && overControls(x, y)) {
            ControlOptions.setLeftClickCasts(!ControlOptions.leftClickCasts());
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (held != null) {
                held = null;
            } else if (slot >= 0 && !row().get(slot).isEmpty()) {
                takeOff(slot);
            }
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        pressX = x;
        pressY = y;
        if (held != null) {
            dropAt(x, y);
            return true;
        }
        held = under(x, y);
        if (held != null) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        picker.release();
        // A drag (press, move, release) drops where the mouse is let go; a plain click keeps the spell on the
        // cursor so a second click can place it.
        // Only a release over a different slot counts as a drop: anywhere else the spell stays on the cursor.
        int slot = slotAt(event.x(), event.y());
        if (held != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && slot >= 0 && slot != held.from()
                && Math.abs(event.x() - pressX) + Math.abs(event.y() - pressY) > 4) {
            dropAt(event.x(), event.y());
            return true;
        }
        return super.mouseReleased(event);
    }

    /** The spell under the mouse, on the staff or in the list at the bottom, or null. */
    private Slot under(double x, double y) {
        int slot = slotAt(x, y);
        if (slot >= 0) {
            return row().get(slot).isEmpty() ? null : row().get(slot);
        }
        if (free) {
            SpellDef def = picker.at(x, y);
            return def == null ? null : new Slot(def.id(), RowChange.FRESH, def.maxUses());
        }
        int place = bag.at(minecraft.player, x, y);
        return place < 0 ? null : loose(place);
    }

    /** The loose spell in this slot of the inventory. */
    private Slot loose(int place) {
        ItemStack stack = minecraft.player.getInventory().getItem(place);
        SpellDef def = SpellStack.spell(stack);
        return def == null ? Slot.EMPTY : new Slot(def.id(), RowChange.LOOSE + place, SpellStack.uses(stack));
    }

    /** Drops the held spell: onto a slot (swapping when it came from another slot), or off the staff. */
    private void dropAt(double x, double y) {
        int slot = slotAt(x, y);
        Slot spell = held;
        held = null;
        boolean onStaff = spell.from() >= 0 && spell.from() < RowChange.LOOSE;
        if (slot >= 0) {
            List<Slot> row = row();
            if (onStaff) {
                row.set(spell.from(), row.get(slot));
            }
            row.set(slot, spell);
            change(row);
        } else if (onStaff) {
            takeOff(spell.from());
        }
    }

    private void takeOff(int slot) {
        List<Slot> row = row();
        row.set(slot, Slot.EMPTY);
        change(row);
    }

    /** Makes the change here and asks the server for it, unless it can't be made. */
    private void change(List<Slot> row) {
        List<String> ids = row.stream().map(Slot::id).toList();
        List<Integer> from = row.stream().map(Slot::from).toList();
        if (ids.equals(row().stream().map(Slot::id).toList()) && from.equals(row().stream().map(Slot::from).toList())) {
            return;
        }
        if (SpellStock.change(minecraft.player, staffStack(), ids, from)) {
            ClientPlayNetworking.send(new SetStaffSpellsPayload(ids, from));
        } else {
            minecraft.player.sendOverlayMessage(Component.literal("You have no room for more spells."));
        }
    }

    /** The staff's row, slot by slot. */
    private List<Slot> row() {
        StaffData data = StaffStack.data(staffStack());
        List<Slot> out = new ArrayList<>();
        for (int i = 0; i < capacity(); i++) {
            boolean filled = i < data.spells().size() && Spells.get(data.spells().get(i)) != null;
            out.add(filled ? new Slot(data.spells().get(i), i, data.usesLeft(i)) : Slot.EMPTY);
        }
        return out;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((search == null || !search.isFocused()) && openKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        if (staff() == null || capacity() != laidOut || free != SpellStock.free(minecraft.player)) {
            onClose(); // the staff left the main hand, or the rules changed
        } else if (held != null && held.from() != RowChange.FRESH) {
            // What is on the cursor may have been taken away meanwhile.
            Slot there = held.from() >= RowChange.LOOSE ? loose(held.from() - RowChange.LOOSE) : row().get(held.from());
            held = there.id().equals(held.id()) ? there : null;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- drawing ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        // 26.4: the mouse position and frame time come from the extractor, not as arguments.
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        super.extractRenderState(g);
        StaffItem s = staff();
        if (s == null) {
            return;
        }
        StaffStats st = StaffStack.stats(staffStack());
        StaffData data = StaffStack.data(staffStack());
        long now = minecraft.level == null ? 0L : minecraft.level.getGameTime();

        g.fill(left, top, left + panelW, top + panelH, PANEL);
        g.outline(left, top, panelW, panelH, SLOT_EDGE);
        g.text(font, s.tier().displayName(), left + 8, top + 8, GOLD);
        String controls = controlsLabel();
        int cw = font.width(controls);
        ctlX = left + panelW - 8 - cw;
        ctlY = top + 6;
        ctlW = cw + 4;
        boolean overCtl = overControls(mouseX, mouseY);
        g.fill(ctlX - 2, ctlY - 1, ctlX + ctlW - 2, ctlY + 11, overCtl ? 0x60FFFFFF : 0x30FFFFFF);
        g.text(font, controls, ctlX, ctlY + 1, overCtl ? WHITE : GREY);

        int y = top + 26;
        int x = left + 8;
        stat(g, x, y, "Slots", Integer.toString(st.capacity()));
        stat(g, x, y += 11, "Mana", Math.round(data.manaNow(st, now)) + " / " + Math.round(st.manaMax()));
        stat(g, x, y += 11, "Mana charge", Math.round(st.manaChargePerSec()) + " /s");
        stat(g, x, y += 11, "Cast delay", seconds(st.castDelayTicks()));
        stat(g, x, y += 11, "Recharge", seconds(st.rechargeTicks()));
        stat(g, x, y += 11, "Spread", String.format(Locale.ROOT, "%.1f°", st.spreadDeg()));
        stat(g, x, y += 11, "Spells/cast", Integer.toString(st.spellsPerCast()));
        stat(g, x, y += 11, "Shuffle", st.shuffle() ? "Yes" : "No");

        g.text(font, st.shuffle() ? "Spell row (casts in random order)" : "Spell row (casts left to right)", rowX, rowY - 12, GREY);
        int next = StaffStack.nextSlot(staffStack());
        List<Slot> row = row();
        for (int i = 0; i < row.size(); i++) {
            int sx = rowX + (i % rowCols) * PITCH;
            int sy = rowY + (i / rowCols) * PITCH;
            g.fill(sx, sy, sx + S, sy + S, SLOT_BG);
            g.outline(sx, sy, S, S, SLOT_EDGE);
            SpellDef def = held != null && held.from() == i ? null : Spells.get(row.get(i).id());
            if (def != null) {
                tile(g, def, row.get(i).uses(), sx, sy);
            }
            if (i == next && held == null) {
                g.outline(sx, sy, S, S, GOLD); // over the spell's own border
            }
        }

        List<SpellDef> always = alwaysCast();
        if (!always.isEmpty()) {
            g.text(font, fitting(left + panelW - rowX, "Always casts (with every shot, for free)", "Always casts (for free)"), rowX, alwaysY - 12, GREY);
            for (int i = 0; i < always.size(); i++) {
                tile(g, always.get(i), rowX + i * PITCH, alwaysY);
            }
        }

        if (free) {
            picker.draw(g, mouseX, mouseY, (def, px, py) -> tile(g, def, def.maxUses(), px, py));
        } else {
            bag.draw(g, font, minecraft.player, held == null ? -1 : held.from() - RowChange.LOOSE, (place, px, py) -> {
                Slot spell = loose(place);
                tile(g, Spells.get(spell.id()), spell.uses(), px, py);
            });
        }
        g.text(font, fitting(panelW - 8, free ? "Click or drag spells onto slots, right-click empties a slot. Changes save at once."
                        : "Click or drag spells onto slots, right-click takes one off. Changes save at once.",
                free ? "Drag spells onto slots, right-click empties one." : "Drag spells onto slots, right-click takes one off."),
                left + 8, top + panelH - 12, GREY);

        if (held != null) {
            SpellDef def = Spells.get(held.id());
            if (def != null) {
                tile(g, def, held.uses(), mouseX - S / 2, mouseY - S / 2);
            }
        } else {
            Slot spell = under(mouseX, mouseY);
            int a = alwaysAt(mouseX, mouseY);
            if (spell != null) {
                showTooltip(g, tooltip(Spells.get(spell.id()), spell.uses(), false), mouseX, mouseY);
            } else if (a >= 0) {
                showTooltip(g, tooltip(always.get(a), always.get(a).maxUses(), true), mouseX, mouseY);
            }
        }
    }

    /** Next to the panel, or over the stats where there is no room for that: it never hides a spell. */
    private void showTooltip(GuiGraphicsExtractor g, List<Component> lines, int mouseX, int mouseY) {
        int beside = left + panelW + 8;
        boolean fits = width - beside >= 110;
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        lines.forEach(line -> wrapped.addAll(font.split(line, fits ? width - beside - 8 : STATS_W)));
        g.setTooltipForNextFrame(font, wrapped, (screenW, screenH, x, y, w, h) -> fits
                ? new Vector2i(beside, Math.clamp(y - 12, 6, Math.max(6, screenH - h - 6)))
                : new Vector2i(left + 8, Math.max(6, top + 24)), mouseX, mouseY, false);
    }

    // ---- controls toggle (header, top right) ----

    private int ctlX;
    private int ctlY;
    private int ctlW;

    private static String controlsLabel() {
        return ControlOptions.leftClickCasts()
                ? "Cast: left click | Aim: right click  [swap]"
                : "Cast: right click | Aim: left click  [swap]";
    }

    private boolean overControls(double x, double y) {
        return ctlW > 0 && x >= ctlX - 2 && x < ctlX + ctlW - 2 && y >= ctlY - 1 && y < ctlY + 11;
    }

    /** The long text, or the short one where that doesn't fit. */
    private String fitting(int room, String text, String shorter) {
        return font.width(text) < room ? text : shorter;
    }

    private void stat(GuiGraphicsExtractor g, int x, int y, String name, String value) {
        g.text(font, name, x, y, GREY);
        g.text(font, value, x + STATS_W - font.width(value), y, WHITE);
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.2f s", ticks / 20.0);
    }

    /** A spell and, if it has limited uses, how many are left; a spent one is dark. */
    private void tile(GuiGraphicsExtractor g, SpellDef def, int uses, int x, int y) {
        tile(g, def, x, y);
        if (uses < 0 || !def.staysLimited() && CasterRules.of(minecraft.player, true).unlimitedUses()) {
            return;
        }
        if (uses == 0) {
            g.fill(x + 1, y + 1, x + S - 1, y + S - 1, SPENT);
        }
        String left = Integer.toString(uses);
        g.text(font, left, x + S - font.width(left), y + S - 8, uses == 0 ? RED : WHITE, true);
    }

    private void tile(GuiGraphicsExtractor g, SpellDef def, int x, int y) {
        g.fill(x + 1, y + 1, x + S - 1, y + S - 1, colour(def));
        g.outline(x, y, S, S, 0xFF000000);
        // Our own 16x16 icon (tools/generate_spell_icons.py), stitched into the GUI atlas as arcana_staves:spell/<id>.
        g.blitSprite(GuiPipeline.TEXTURED, ArcanaStaves.id("spell/" + def.id()), x + 2, y + 2, 16, 16);
    }

    private static int colour(SpellDef def) {
        if (def.trigger() != TriggerKind.NONE) {
            return 0xFF2F7A3E; // projectile with a trigger
        }
        return colour(def.kind());
    }

    static int colour(SpellKind kind) {
        return switch (kind) {
            case PROJECTILE -> 0xFF9A3A26;
            case MODIFIER -> 0xFF34539A;
            case MULTICAST -> 0xFF9A7A22;
            case PASSIVE -> 0xFF2F6E78;
            default -> 0xFF6A3E8E;
        };
    }

    private static String kindName(SpellDef def) {
        if (def.kind() == SpellKind.PROJECTILE && def.trigger() == TriggerKind.TIMER) {
            return "Projectile with timer";
        }
        if (def.kind() == SpellKind.PROJECTILE && def.trigger() != TriggerKind.NONE) {
            return "Projectile with trigger";
        }
        return switch (def.kind()) {
            case PROJECTILE -> "Projectile";
            case AREA -> "Static projectile";
            case MODIFIER -> "Modifier";
            case MULTICAST -> "Multicast";
            default -> def.kind().name().charAt(0) + def.kind().name().substring(1).toLowerCase(Locale.ROOT);
        };
    }

    static List<Component> tooltip(SpellDef def, int uses, boolean always) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(def.displayName()));
        lines.add(Component.literal(kindName(def)).withColor(GREY));
        lines.add(Component.literal("Mana: " + (always ? Math.min(0, def.manaCost()) : def.manaCost())));
        if (def.limited() && !always) {
            lines.add(Component.literal(uses == def.maxUses() ? "Uses: " + uses
                    : "Uses left: " + uses + " of " + def.maxUses()));
        }
        if (def.kind() == SpellKind.MULTICAST) {
            lines.add(Component.literal(def.draw() == SpellDef.DRAW_ALL ? "Casts all spells after it at once"
                    : "Casts " + def.draw() + " spells at once"));
        } else if (def.kind() == SpellKind.MODIFIER) {
            lines.add(Component.literal(def.addedTrigger() != TriggerKind.NONE
                    ? "Changes the next projectile" : "Changes every projectile cast with it"));
        } else if (def.trigger() == TriggerKind.TIMER) {
            lines.add(Component.literal("Casts " + next(def) + " a moment after it's cast"));
        } else if (def.trigger() == TriggerKind.EXPIRE) {
            lines.add(Component.literal("Casts " + next(def) + " where it ends"));
        } else if (def.trigger() != TriggerKind.NONE) {
            lines.add(Component.literal("Casts " + next(def) + " where it hits"));
        }
        if (!def.description().isEmpty()) {
            lines.add(Component.literal(def.description()).withColor(GREY));
        }
        if (def.castDelayDelta() != 0) {
            lines.add(Component.literal("Cast delay: " + signed(def.castDelayDelta() / 20.0) + " s"));
        }
        if (def.rechargeDelta() != 0) {
            lines.add(Component.literal("Recharge: " + signed(def.rechargeDelta() / 20.0) + " s"));
        }
        return lines;
    }

    private static String next(SpellDef def) {
        return def.draw() > 1 ? "the next " + def.draw() + " spells" : "the next spell";
    }

    private static String signed(double v) {
        return String.format(Locale.ROOT, "%+.2f", v);
    }
}
