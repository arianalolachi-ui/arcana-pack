package dev.arcana.materials.client;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.network.ClientFpsPayload;
import dev.arcana.materials.network.SimHudPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.Locale;

/** The simulation readout, top left. Everything but the frame rate comes from the server once a second. */
public final class SimHud {
    private static final int BACK = 0xA0101018;
    private static final int TEXT = 0xFFE8E8F0;
    private static final int WARN = 0xFFFF9A2E;
    private static final int LINE = 10;

    private static SimHudPayload latest;

    private SimHud() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(SimHudPayload.TYPE, (payload, context) -> {
            latest = payload.on() ? payload : null;
            if (payload.on() && ClientPlayNetworking.canSend(ClientFpsPayload.TYPE)) {
                ClientPlayNetworking.send(new ClientFpsPayload(Minecraft.getInstance().getFps()));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> latest = null);
        HudElementRegistry.addLast(ArcanaMaterials.id("sim_hud"), SimHud::draw);
    }

    private static void draw(GuiGraphicsExtractor g) {
        SimHudPayload p = latest;
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.player == null) {
            return;
        }
        boolean slowed = p.speed() < 0.995F;
        boolean shrunk = p.scale() < 0.995F;
        List<String> lines = List.of(
                "Materials: " + p.status() + (slowed ? ", slowed to " + percent(p.speed()) : ""),
                line("server tick  %.1f ms (worst %.1f)", p.tickMs(), p.tickMaxMs()),
                line("simulation  %.2f ms (worst %.2f) of %.1f", p.simMs(), p.simMaxMs(), p.budgetMs())
                        + (shrunk ? ", budget at " + percent(p.scale()) : ""),
                line("chunks + packets  %.2f ms (worst %.2f)", p.worldMs(), p.worldMaxMs()),
                line("cells  %,d per tick", p.cells()),
                line("block writes  %,d of %,d per tick", p.writes(), p.writeCap()),
                line("sent  %,d blocks in %d sections, %d packets per tick", p.cellsSent(), p.sectionsSent(), p.packets()),
                line("sections  %d awake, %d in the grid", p.awakeSections(), p.trackedSections()),
                line("%d FPS", mc.getFps()));
        int width = 0;
        for (String s : lines) {
            width = Math.max(width, mc.font.width(s));
        }
        g.fill(2, 2, 2 + width + 6, 2 + lines.size() * LINE + 4, BACK);
        for (int i = 0; i < lines.size(); i++) {
            boolean warn = i == 0 && slowed || i == 1 && p.tickMs() > 25 || i == 2 && shrunk;
            g.text(mc.font, lines.get(i), 5, 5 + i * LINE, warn ? WARN : TEXT, true);
        }
    }

    private static String line(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }

    private static String percent(float f) {
        return Math.round(f * 100) + "%";
    }
}
