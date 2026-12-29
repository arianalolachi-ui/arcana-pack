package dev.arcana.perks.client;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Your perks as icons at the top left, and what the perk under the crosshair does. */
final class PerkHud {

    private static final int MARGIN = 6;
    private static final int ICON = 16;
    private static final int GAP = 2;
    private static final int PER_ROW = 8;
    private static final int TEXT_WIDTH = 200;
    private static final int BELOW_CROSSHAIR = 16;
    private static final int PAD = 4;
    private static final int BACK = 0xC0101018;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int SPENT = 0xB0101018;
    private static final int GOLD = 0xFFFFC857;
    private static final int GREY = 0xFFB8B8C8;

    private PerkHud() {
    }

    static void init() {
        HudElementRegistry.addLast(ArcanaPerks.id("owned"), PerkHud::owned);
        HudElementRegistry.addLast(ArcanaPerks.id("aimed_at"), PerkHud::aimedAt);
    }

    private static void owned(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Map<String, Integer> counts = new LinkedHashMap<>(); // in the order they were taken
        PerkManager.taken(mc.player).forEach(id -> counts.merge(id, 1, Integer::sum));
        int i = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            boolean spent = e.getKey().equals(PerkRun.SPENT_WIND);
            Perk perk = spent ? Perks.SECOND_WIND : Perks.get(e.getKey());
            if (perk == null) {
                continue;
            }
            int x = MARGIN + i % PER_ROW * (ICON + GAP);
            int y = MARGIN + i / PER_ROW * (ICON + GAP);
            g.blitSprite(GuiPipeline.TEXTURED, ArcanaPerksClient.sprite(perk), x, y, ICON, ICON);
            if (spent) {
                g.fill(x, y, x + ICON, y + ICON, SPENT);
            }
            if (e.getValue() > 1) {
                String n = String.valueOf(e.getValue());
                g.text(mc.font, n, x + ICON - mc.font.width(n), y + ICON - mc.font.lineHeight + 2, WHITE, true);
            }
            i++;
        }
    }

    private static void aimedAt(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null || !(mc.crosshairPickEntity instanceof PerkPickup pickup)
                || pickup.perk() == null) {
            return;
        }
        Font font = mc.font;
        Perk perk = pickup.perk();
        List<FormattedCharSequence> lines = font.split(Component.literal(perk.description()), TEXT_WIDTH);
        Component how = Component.empty().append(mc.options.keyUse.getTranslatedKeyMessage()).append(" to take it");
        int width = Math.max(font.width(perk.name()), font.width(how));
        for (FormattedCharSequence line : lines) {
            width = Math.max(width, font.width(line));
        }
        int centre = g.guiWidth() / 2;
        int y = g.guiHeight() / 2 + BELOW_CROSSHAIR;
        int height = (lines.size() + 2) * (font.lineHeight + 1);
        g.fill(centre - width / 2 - PAD, y - PAD, centre + (width + 1) / 2 + PAD, y + height + PAD - 1, BACK);
        g.centeredText(font, perk.name(), centre, y, GOLD);
        y += font.lineHeight + 1;
        for (FormattedCharSequence line : lines) {
            g.centeredText(font, line, centre, y, WHITE);
            y += font.lineHeight + 1;
        }
        g.centeredText(font, how, centre, y, GREY);
    }
}
