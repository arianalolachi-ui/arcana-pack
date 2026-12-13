package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The held staff's bars, top right like a Noita wand: mana, then the wait (cast delay, or recharge after the last
 * spell), then the slot row with the next spell to fire outlined.
 *
 * <p>Everything comes from the staff's synced item component. Mana is worked out on the client from
 * {@code (mana, mana_tick)} and the game clock (plus the frame's partial tick), so the bar fills smoothly with no
 * per-tick item writes. The wait bar runs from the last shot ({@code manaTick}, which every shot stamps) to
 * {@code readyTick}.
 */
public final class StaffHud {

    private static final int BAR_W = 90;
    private static final int BAR_H = 5;
    private static final int MARGIN = 6;
    private static final int ICON = 10;

    private static final int FRAME = 0xC0101018;
    private static final int MANA = 0xFF3F8CFF;
    private static final int MANA_LOW = 0xFF7F4FD0;
    private static final int RECHARGE = 0xFFFF9A2E;
    private static final int DELAY = 0xFFB8B8C8;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int GOLD = 0xFFFFC857;

    private StaffHud() {
    }

    public static void init() {
        HudElementRegistry.addLast(ArcanaStaves.id("staff_hud"), StaffHud::draw);
    }

    private static void draw(GuiGraphicsExtractor g) {
        DeltaTracker delta = g.deltaTracker();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof StaffItem staff)) {
            return;
        }
        StaffStats st = staff.tier().stats();
        StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
        float partial = delta.getGameTimeDeltaPartialTick(true);
        double now = mc.level.getGameTime() + partial;

        int x = g.guiWidth() - MARGIN - BAR_W;
        int y = MARGIN;

        // Mana
        double mana = data.mana() < 0 ? st.manaMax()
                : Math.min(st.manaMax(), data.mana() + st.manaChargePerTick() * Math.max(0.0, now - data.manaTick()));
        bar(g, x, y, mana / st.manaMax(), mana < st.manaMax() * 0.25 ? MANA_LOW : MANA);
        String manaText = Math.round(mana) + "/" + Math.round(st.manaMax());
        g.text(mc.font, manaText, x - 4 - mc.font.width(manaText), y - 2, TEXT, true);

        // Wait: cast delay, or recharge once the staff is back at its first slot
        y += BAR_H + 4;
        double left = data.readyTick() - now;
        if (left > 0) {
            boolean recharging = data.pos() == 0;
            double total = Math.max(1.0, data.readyTick() - data.manaTick());
            bar(g, x, y, 1.0 - Math.min(1.0, left / total), recharging ? RECHARGE : DELAY);
            String label = recharging ? "recharge" : "delay";
            g.text(mc.font, label, x - 4 - mc.font.width(label), y - 2, recharging ? RECHARGE : DELAY, true);
        } else {
            bar(g, x, y, 1.0, DELAY);
        }

        // Slot row, next to fire outlined
        y += BAR_H + 5;
        List<String> spells = data.spells();
        int next = nextSlot(data);
        int cols = Math.min(st.capacity(), BAR_W / (ICON + 1));
        int rowX = x + BAR_W - cols * (ICON + 1) + 1;
        for (int i = 0; i < st.capacity(); i++) {
            int sx = rowX + (i % cols) * (ICON + 1);
            int sy = y + (i / cols) * (ICON + 1);
            g.fill(sx, sy, sx + ICON, sy + ICON, FRAME);
            SpellDef def = i < spells.size() ? Spells.get(spells.get(i)) : null;
            if (def != null) {
                g.blitSprite(GuiPipeline.TEXTURED, ArcanaStaves.id("spell/" + def.id()), sx + 1, sy + 1, ICON - 2, ICON - 2);
            }
            if (i == next) {
                g.outline(sx - 1, sy - 1, ICON + 2, ICON + 2, GOLD);
            }
        }
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, double fraction, int colour) {
        g.fill(x - 1, y - 1, x + BAR_W + 1, y + BAR_H + 1, FRAME);
        int w = (int) Math.round(BAR_W * Math.max(0.0, Math.min(1.0, fraction)));
        if (w > 0) {
            g.fill(x, y, x + w, y + BAR_H, colour);
        }
    }

    /** Slot index of the next spell (the staff's position counts filled slots only), or -1 if it has none. */
    private static int nextSlot(StaffData data) {
        int filled = 0;
        int first = -1;
        for (int i = 0; i < data.spells().size(); i++) {
            if (Spells.get(data.spells().get(i)) == null) {
                continue;
            }
            if (first < 0) {
                first = i;
            }
            if (filled == data.pos()) {
                return i;
            }
            filled++;
        }
        return first;
    }
}
