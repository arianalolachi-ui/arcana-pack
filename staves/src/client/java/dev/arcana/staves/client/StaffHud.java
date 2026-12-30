package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The held staff's bars, top right like a Noita wand: mana, then the wait (cast delay, or recharge after the last
 * spell), then the slot row: the spells of the shot in progress glow gold, the next spell to fire has a dotted
 * outline (not on a shuffle staff, where it is a surprise). Spells with limited uses show how many are left.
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
    /** The bestiary draws its health bar in the top row, so these bars start one row lower next to it. */
    private static final int TOP = MARGIN + (FabricLoader.getInstance().isModLoaded("arcana_bestiary") ? BAR_H + 4 : 0);
    private static final int ICON = 10;

    private static final int FRAME = 0xC0101018;
    private static final int MANA = 0xFF3F8CFF;
    private static final int MANA_LOW = 0xFF7F4FD0;
    private static final int RECHARGE = 0xFFFF9A2E;
    private static final int DELAY = 0xFFB8B8C8;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int GOLD = 0xFFFFC857;
    private static final int GOLD_GLOW = 0x70FFC857;
    private static final int NEXT_DOTS = 0xFFE8E8F0;
    private static final int SPENT = 0xB0000000;
    private static final int SPENT_TEXT = 0xFFFF6B6B;
    /** The casting highlight stays at least this long after a shot, even when the staff is ready sooner. */
    private static final int CAST_HIGHLIGHT_MIN_TICKS = 8;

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
        if (!(stack.getItem() instanceof StaffItem)) {
            return;
        }
        StaffStats st = StaffStack.stats(stack);
        StaffData data = StaffStack.data(stack);
        float partial = delta.getGameTimeDeltaPartialTick(true);
        double now = mc.level.getGameTime() + partial;

        int x = g.guiWidth() - MARGIN - BAR_W;
        int y = TOP;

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
            boolean recharging = data.recharging();
            double total = Math.max(1.0, data.readyTick() - data.manaTick());
            bar(g, x, y, 1.0 - Math.min(1.0, left / total), recharging ? RECHARGE : DELAY);
            String label = recharging ? "recharge" : "delay";
            g.text(mc.font, label, x - 4 - mc.font.width(label), y - 2, recharging ? RECHARGE : DELAY, true);
        } else {
            bar(g, x, y, 1.0, DELAY);
        }

        // Slot row: the shot in progress highlighted, the next spell dotted
        y += BAR_H + 5;
        List<String> spells = data.spells();
        int next = StaffStack.nextSlot(stack);
        boolean casting = !data.castSlots().isEmpty()
                && now < Math.max(data.readyTick(), data.swingTick() + CAST_HIGHLIGHT_MIN_TICKS);
        boolean[] cast = castingSlots(data, casting, st.capacity());
        boolean unlimited = CasterRules.of(mc.player, true).unlimitedUses();
        int cols = Math.min(st.capacity(), BAR_W / (ICON + 1));
        int rowX = x + BAR_W - cols * (ICON + 1) + 1;
        for (int i = 0; i < st.capacity(); i++) {
            int sx = rowX + (i % cols) * (ICON + 1);
            int sy = y + (i / cols) * (ICON + 1);
            g.fill(sx, sy, sx + ICON, sy + ICON, cast[i] ? GOLD_GLOW : FRAME);
            SpellDef def = i < spells.size() ? Spells.get(spells.get(i)) : null;
            if (def != null) {
                g.blitSprite(GuiPipeline.TEXTURED, ArcanaStaves.id("spell/" + def.id()), sx + 1, sy + 1, ICON - 2, ICON - 2);
                int uses = unlimited && !def.staysLimited() ? SpellDef.UNLIMITED : data.usesLeft(i);
                if (uses >= 0) {
                    uses(g, mc.font, uses, sx, sy);
                }
            }
            if (cast[i]) {
                g.outline(sx - 1, sy - 1, ICON + 2, ICON + 2, GOLD);
            }
            if (i == next) {
                int o = cast[i] ? 2 : 1; // outside the gold outline when the same slot is both
                dotted(g, sx - o, sy - o, ICON + 2 * o, ICON + 2 * o, NEXT_DOTS);
            }
        }
    }

    /** Uses left, in half-size digits in the icon's corner; a spent spell is dark. */
    private static void uses(GuiGraphicsExtractor g, Font font, int uses, int x, int y) {
        if (uses == 0) {
            g.fill(x, y, x + ICON, y + ICON, SPENT);
        }
        String left = Integer.toString(uses);
        // Dark behind the digits: the tile of a spell that has just fired is as bright as they are.
        g.fill(x + ICON - (font.width(left) + 1) / 2 - 1, y + ICON - 5, x + ICON, y + ICON, SPENT);
        g.pose().pushMatrix();
        g.pose().translate(x + ICON - font.width(left) * 0.5f, y + ICON - 4.0f);
        g.pose().scale(0.5f, 0.5f);
        g.text(font, left, 0, 0, uses == 0 ? SPENT_TEXT : TEXT, true);
        g.pose().popMatrix();
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, double fraction, int colour) {
        g.fill(x - 1, y - 1, x + BAR_W + 1, y + BAR_H + 1, FRAME);
        int w = (int) Math.round(BAR_W * Math.max(0.0, Math.min(1.0, fraction)));
        if (w > 0) {
            g.fill(x, y, x + w, y + BAR_H, colour);
        }
    }

    /** A 1-pixel dotted rectangle outline (every other pixel). */
    private static void dotted(GuiGraphicsExtractor g, int x, int y, int w, int h, int colour) {
        for (int i = 0; i < w; i += 2) {
            g.fill(x + i, y, x + i + 1, y + 1, colour);
            g.fill(x + w - 1 - i, y + h - 1, x + w - i, y + h, colour);
        }
        for (int i = 2; i < h - 1; i += 2) {
            g.fill(x, y + i, x + 1, y + i + 1, colour);
            g.fill(x + w - 1, y + h - 1 - i, x + w, y + h - i, colour);
        }
    }

    /** Per slot: part of the shot in progress. The staff stores row positions among filled slots; map them back. */
    private static boolean[] castingSlots(StaffData data, boolean casting, int capacity) {
        boolean[] out = new boolean[Math.max(data.spells().size(), capacity)];
        if (!casting) {
            return out;
        }
        List<Integer> slots = data.filledSlots();
        for (int i : data.castSlots()) {
            if (i < slots.size()) {
                out[slots.get(i)] = true;
            }
        }
        return out;
    }
}
