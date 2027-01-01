package dev.arcana.bestiary.client;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.HurtLook;
import dev.arcana.bestiary.health.PlayerHealth;
import dev.arcana.bestiary.health.PlayerShape;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Being hurt and having little health left, as in Noita: red at the edges of the picture ({@link HurtLook}). No tilting. */
final class HurtScreen {

    private static final Identifier HIT = ArcanaBestiary.id("textures/misc/hurt.png");
    private static final Identifier LOW = ArcanaBestiary.id("textures/misc/low_health.png");
    private static final int HIT_COLOUR = 0xE01818;
    private static final int LOW_COLOUR = 0xC02A08;

    private static LocalPlayer whose;
    private static HurtLook.Eye eye;
    private static long lastDraw;

    private HurtScreen() {
    }

    static void init() {
        HudElementRegistry.addFirst(ArcanaBestiary.id("hurt"), HurtScreen::draw); // under the bars and the text
        ClientLifecycleEvents.CLIENT_STARTED.register(HurtScreen::tiltOffOnce);
    }

    /**
     * Minecraft tilts the camera at every hit; Noita has nothing like it. Its own option for that is turned off the first time
     * the game starts with this mod, and never again: whoever wants the tilt can turn it on in the accessibility options.
     */
    private static void tiltOffOnce(Minecraft mc) {
        Path done = FabricLoader.getInstance().getConfigDir().resolve("arcana_bestiary").resolve("damage_tilt_turned_off");
        if (Files.exists(done)) {
            return;
        }
        if (mc.options.damageTiltStrength().get() == 1.0) { // Minecraft's own value; any other is the player's choice
            mc.options.damageTiltStrength().set(0.0);
            mc.options.save();
        }
        try {
            Files.createDirectories(done.getParent());
            Files.writeString(done, "The camera tilt of being hurt has been turned off once. Delete this file to have that done again.\n");
        } catch (IOException e) {
            ArcanaBestiary.LOGGER.warn("Can't write {}: the camera tilt will be turned off at the next start too", done, e);
        }
    }

    private static void draw(GuiGraphicsExtractor g) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || !PlayerHealth.has(player)) {
            whose = null;
            return;
        }
        long now = Util.getMillis();
        EnemyType kind = PlayerShape.of(player);
        String shape = kind == null ? null : kind.id();
        if (player != whose) { // a new life or another world: nothing has hit this one yet
            whose = player;
            eye = new HurtLook.Eye(player.getHealth(), shape);
        }
        double red = eye.see(player.getHealth(), shape, (now - lastDraw) / 1000.0);
        lastDraw = now;
        cover(g, LOW, LOW_COLOUR, player.isAlive() ? HurtLook.low(player.getHealth()) : 0.0);
        cover(g, HIT, HIT_COLOUR, red);
    }

    private static void cover(GuiGraphicsExtractor g, Identifier picture, int colour, double strength) {
        int alpha = (int) Math.round(255 * strength);
        if (alpha > 0) {
            g.blit(GuiPipeline.TEXTURED, picture, 0, 0, 0.0f, 0.0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight(),
                    alpha << 24 | colour);
        }
    }
}
