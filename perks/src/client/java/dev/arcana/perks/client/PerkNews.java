package dev.arcana.perks.client;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Says what you just got, for a few seconds, whoever took it: icon, name and what it does, one under the other when a Blind Bargain
 * gives several. It watches your perks, so it works however you came by them.
 */
final class PerkNews {

    private static final int SHOW_TICKS = 90;
    private static final int MORE_TICKS_PER_PERK = 40;
    /** Perks that arrive while you are still joining are the ones you already had. */
    private static final int JOINING_TICKS = 40;
    private static final int ICON = 16;
    private static final int GAP = 6;
    private static final int PAD = 5;
    private static final int TEXT_WIDTH = 210;
    private static final int BACK = 0xC0101018;
    private static final int GOLD = 0xFFFFC857;
    private static final int WHITE = 0xFFFFFFFF;

    private static List<String> known = List.of();
    private static List<Perk> news = List.of();
    /** Who took them, if it was someone else. */
    private static String by = "";
    private static int ticksLeft;

    private PerkNews() {
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(PerkNews::tick);
        HudElementRegistry.addLast(ArcanaPerks.id("news"), PerkNews::draw);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            known = List.of();
            ticksLeft = 0;
            return;
        }
        ticksLeft = Math.max(0, ticksLeft - 1);
        List<String> now = PerkManager.taken(player);
        if (now.equals(known)) {
            return;
        }
        List<String> gained = new ArrayList<>(now);
        known.forEach(gained::remove); // one entry per copy
        known = now;
        Set<Perk> perks = new LinkedHashSet<>();
        gained.forEach(id -> perks.add(Perks.get(id)));
        perks.remove(null);
        if (player.tickCount > JOINING_TICKS && !perks.isEmpty()) {
            news = List.copyOf(perks);
            List<String> names = PerkManager.takenBy(player);
            String last = names.isEmpty() ? "" : names.getLast();
            by = last.isEmpty() || last.equals(player.getName().getString()) ? "" : " (" + last + " took it)";
            ticksLeft = SHOW_TICKS + MORE_TICKS_PER_PERK * (news.size() - 1);
        } else if (perks.isEmpty()) {
            ticksLeft = 0;
        }
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (ticksLeft == 0 || mc.player == null || mc.gui.screen() != null) {
            return;
        }
        Font font = mc.font;
        int line = font.lineHeight + 1;
        int left = (g.guiWidth() - ICON - GAP - TEXT_WIDTH) / 2;
        int y = g.guiHeight() / 7;
        for (Perk perk : news) {
            List<FormattedCharSequence> text = font.split(Component.literal(perk.description()), TEXT_WIDTH);
            int height = Math.max(ICON, (text.size() + 1) * line);
            g.fill(left - PAD, y - PAD, left + ICON + GAP + TEXT_WIDTH + PAD, y + height + PAD - 1, BACK);
            g.blitSprite(GuiPipeline.TEXTURED, ArcanaPerksClient.sprite(perk), left, y, ICON, ICON);
            int x = left + ICON + GAP;
            g.text(font, perk.name() + by, x, y, GOLD, true);
            for (int i = 0; i < text.size(); i++) {
                g.text(font, text.get(i), x, y + (i + 1) * line, WHITE, true);
            }
            y += height + 2 * PAD + 1;
        }
    }
}
