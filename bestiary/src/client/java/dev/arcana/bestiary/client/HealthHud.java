package dev.arcana.bestiary.client;

import dev.arcana.bestiary.engine.PlayerRules;
import dev.arcana.bestiary.health.PlayerHealth;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * The health bar, top right as in Noita, in the same shape as the staff's mana bar under it (staves, StaffHud leaves
 * this row free). What a hit just took stays pale for a moment, and the frame blinks red when health is low. It takes
 * the place of Minecraft's hearts and food, which come back when the pack's health rules are off.
 */
public final class HealthHud {

    private static final int BAR_W = 90;
    private static final int BAR_H = 5;
    private static final int MARGIN = 6;

    private static final int FRAME = 0xC0101018;
    private static final int FRAME_LOW = 0xFFD02828;
    private static final int HEALTH = 0xFF4CC24A;
    private static final int LOST = 0xFFF0E2C8;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_LOW = 0xFFFF6A5A;

    private static final long BLINK_MS = 250;
    /** The pale part shrinks by this many points a second. */
    private static final double LOST_PER_SECOND = 60.0;

    private static double pale;
    private static long lastDraw;

    private HealthHud() {
    }

    public static void init() {
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, hearts -> g -> {
            if (ours()) {
                draw(g);
            } else {
                hearts.extractRenderState(g);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, food -> g -> {
            if (!ours()) {
                food.extractRenderState(g);
            }
        });
        // The armour and air rows sit on top of these two; let them drop into the empty space.
        HudStatusBarHeightRegistry.replaceLeft(VanillaHudElements.HEALTH_BAR,
                hearts -> player -> PlayerHealth.has(player) ? 0 : hearts.getStatusBarHeight(player));
        HudStatusBarHeightRegistry.replaceRight(VanillaHudElements.FOOD_BAR,
                food -> player -> PlayerHealth.has(player) ? 0 : food.getStatusBarHeight(player));
    }

    private static boolean ours() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && PlayerHealth.has(mc.player);
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        double health = mc.player.getHealth();
        double max = mc.player.getMaxHealth();
        long now = Util.getMillis();
        pale = Math.max(health, pale - LOST_PER_SECOND * (now - lastDraw) / 1000.0);
        lastDraw = now;

        boolean low = health <= PlayerRules.LOW_HEALTH;
        int x = g.guiWidth() - MARGIN - BAR_W;
        int y = MARGIN;
        g.fill(x - 1, y - 1, x + BAR_W + 1, y + BAR_H + 1, low && now / BLINK_MS % 2 == 0 ? FRAME_LOW : FRAME);
        g.fill(x, y, x + BAR_W, y + BAR_H, 0xFF101018);
        int left = width(health, max);
        g.fill(x, y, x + left, y + BAR_H, HEALTH);
        g.fill(x + left, y, x + width(pale, max), y + BAR_H, LOST);

        String text = (int) Math.ceil(health) + "/" + Math.round(max);
        g.text(mc.font, text, x - 4 - mc.font.width(text), y - 2, low ? TEXT_LOW : TEXT, true);
    }

    /** Pixels of the bar for this much health: none only when there is none. */
    private static int width(double health, double max) {
        return (int) Math.ceil(BAR_W * Math.max(0.0, Math.min(1.0, health / max)));
    }
}
