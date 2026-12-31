package dev.arcana.bestiary.client;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.api.Gold;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

import java.util.Locale;

/** Everybody's gold (one purse), left of the health bar. It lights up for a moment when it changes. */
public final class GoldHud {

    /** From the right edge: past the health bar and its numbers (HealthHud). */
    private static final int RIGHT = 6 + 90 + 4 + 60;
    private static final int TOP = 4;
    private static final int COIN = 7;
    private static final int TEXT = 0xFFFFD65A;
    private static final int TEXT_NEW = 0xFFFFFFFF;
    private static final long LIT_MS = 400;

    private static int last;
    private static long changed;

    private GoldHud() {
    }

    public static void init() {
        HudElementRegistry.addLast(ArcanaBestiary.id("gold"), GoldHud::draw);
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) {
            return;
        }
        int gold = Gold.get(mc.player);
        long now = Util.getMillis();
        if (gold != last) {
            last = gold;
            changed = now;
        }
        String text = String.format(Locale.ROOT, "%,d", gold);
        int x = g.guiWidth() - RIGHT - mc.font.width(text);
        g.text(mc.font, text, x, TOP, now - changed < LIT_MS ? TEXT_NEW : TEXT, true);
        int cx = x - COIN - 3;
        g.fill(cx + 1, TOP, cx + COIN - 1, TOP + COIN, 0xFF8A5A14);
        g.fill(cx, TOP + 1, cx + COIN, TOP + COIN - 1, 0xFF8A5A14);
        g.fill(cx + 1, TOP + 1, cx + COIN - 1, TOP + COIN - 1, 0xFFF2B632);
        g.fill(cx + 2, TOP + 2, cx + 3, TOP + COIN - 3, 0xFFFFF0B0);
    }
}
