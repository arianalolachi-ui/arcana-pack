package dev.arcana.staves.client;

import dev.arcana.staves.component.SpellStock;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/** The player's loose spells at the bottom of the staff screen, where staffs can only be given spells one has. */
final class SpellBag {

    private static final int PITCH = StaffScreen.PITCH;
    private static final int S = StaffScreen.S;
    private static final int TITLE = 14;

    private int x;
    private int y; // of the first line of spells
    private int cols = 1;

    private static int columns(int width) {
        return Math.clamp((width + PITCH - S) / PITCH, 1, SpellStock.ROOM);
    }

    static int height(int width) {
        return TITLE + (SpellStock.ROOM + columns(width) - 1) / columns(width) * PITCH;
    }

    void place(int x, int top, int width) {
        this.x = x;
        this.y = top + TITLE;
        cols = columns(width);
    }

    /** The inventory slot of the spell under the mouse, or -1. */
    int at(Player player, double mx, double my) {
        List<Integer> slots = SpellStock.slots(player);
        int i = placeAt(mx, my);
        return i >= 0 && i < slots.size() ? slots.get(i) : -1;
    }

    private int placeAt(double mx, double my) {
        int col = (int) Math.floor((mx - x) / PITCH);
        int line = (int) Math.floor((my - y) / PITCH);
        boolean on = col >= 0 && col < cols && line >= 0 && mx < x + col * PITCH + S && my < y + line * PITCH + S;
        return on && line * cols + col < SpellStock.ROOM ? line * cols + col : -1;
    }

    interface TilePainter {
        void paint(int inventorySlot, int x, int y);
    }

    /** @param hidden the inventory slot of the spell on the cursor, or -1 */
    void draw(GuiGraphicsExtractor g, Font font, Player player, int hidden, TilePainter tiles) {
        List<Integer> slots = SpellStock.slots(player);
        g.text(font, "Your spells (" + slots.size() + " of " + SpellStock.ROOM + ")", x, y - 12, StaffScreen.GREY);
        for (int i = 0; i < SpellStock.ROOM; i++) {
            int sx = x + (i % cols) * PITCH;
            int sy = y + (i / cols) * PITCH;
            g.fill(sx, sy, sx + S, sy + S, StaffScreen.SLOT_BG);
            g.outline(sx, sy, S, S, StaffScreen.SLOT_EDGE);
            if (i < slots.size() && slots.get(i) != hidden) {
                tiles.paint(slots.get(i), sx, sy);
            }
        }
    }
}
