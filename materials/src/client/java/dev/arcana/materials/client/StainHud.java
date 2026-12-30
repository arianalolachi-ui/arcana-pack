package dev.arcana.materials.client;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.sim.Stains;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.materials.world.StainEffects;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;

/**
 * The stains you wear, down the right side as in Noita: an icon, the name and how much of you it covers. Stains too
 * thin to do anything are not shown.
 */
final class StainHud {
    private static final int MARGIN = 6;
    private static final int ICON = 9;
    private static final int ROW = 12;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int HARMFUL = 0xFFB6F26A;

    private StainHud() {
    }

    static void init() {
        HudElementRegistry.addLast(ArcanaMaterials.id("stains"), StainHud::draw);
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) {
            return;
        }
        Stains stains = StainEffects.of(mc.player);
        int x = g.guiWidth() - MARGIN - ICON;
        // Below the staff's bars and slots, however many of those there are.
        int y = g.guiHeight() * 2 / 5;
        for (Stain s : Stain.values()) {
            if (!stains.has(s)) {
                continue;
            }
            g.blitSprite(GuiPipeline.TEXTURED, ArcanaMaterials.id("stain/" + s.id()), x, y, ICON, ICON);
            Component text = Component.translatable("stain.arcana_materials." + s.id(),
                    Math.round(stains.cover(s) * 100));
            g.text(mc.font, text, x - 4 - mc.font.width(text), y + 1, s.isHarmful() ? HARMFUL : TEXT, true);
            y += ROW;
        }
        // And what was drunk and still works.
        Stomach stomach = Drinking.of(mc.player);
        for (Stomach.Effect e : Stomach.Effect.values()) {
            double left = stomach.left(e);
            if (e.power() == null || left <= 0) {
                continue;
            }
            Stain like = Stain.of(e.power());
            g.blitSprite(GuiPipeline.TEXTURED, ArcanaMaterials.id("stain/" + like.id()), x, y, ICON, ICON);
            Component text = Component.translatable("arcana_materials.drunk",
                    Component.translatable("power.arcana_materials." + like.id()), (int) Math.ceil(left));
            g.text(mc.font, text, x - 4 - mc.font.width(text), y + 1, like.isHarmful() ? HARMFUL : TEXT, true);
            y += ROW;
        }
    }
}
