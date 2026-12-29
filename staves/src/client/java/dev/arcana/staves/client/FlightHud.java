package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.network.FlightPayload;
import dev.arcana.staves.rules.Flight;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The levitation bar, top right under the health bar as in Noita, in the shape of the other bars there. The held
 * staff's bars (StaffHud) move down a row to make room, but not in Creative, where there is no levitation.
 */
public final class FlightHud {

    private static final int BAR_W = 90;
    private static final int BAR_H = 5;
    private static final int MARGIN = 6;
    private static final int ROW = BAR_H + 4;
    /** Under the bestiary's health bar, or in its place without the bestiary. */
    private static final int TOP = MARGIN + (FabricLoader.getInstance().isModLoaded("arcana_bestiary") ? ROW : 0);

    private static final int FRAME = 0xC0101018;
    private static final int CHARGE = 0xFFFFB347;
    private static final int CHARGE_LOW = 0xFFE0662E;
    private static final double LOW = 0.25;

    /** Seconds. The client's count runs a little ahead of the server's, by as much as the connection is slow. */
    private static final double TOLERANCE = 0.4;

    private FlightHud() {
    }

    /** After {@link StaffHud#init}. */
    public static void init() {
        HudElementRegistry.addLast(ArcanaStaves.id("flight_hud"), FlightHud::draw);
        HudElementRegistry.replaceElement(ArcanaStaves.id("staff_hud"), staff -> g -> {
            g.pose().pushMatrix();
            g.pose().translate(0, shown() ? ROW : 0);
            staff.extractRenderState(g);
            g.pose().popMatrix();
        });
        ClientPlayNetworking.registerGlobalReceiver(FlightPayload.TYPE, (payload, context) -> {
            Flight flight = Levitation.of(context.player());
            if (Math.abs(flight.secondsLeft() - payload.secondsLeft()) > TOLERANCE) {
                flight.setSecondsLeft(payload.secondsLeft());
            }
        });
    }

    private static boolean shown() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && Levitation.has(mc.player);
    }

    private static void draw(GuiGraphicsExtractor g) {
        if (!shown()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double share = Levitation.of(mc.player).share();
        int colour = share < LOW ? CHARGE_LOW : CHARGE;
        int x = g.guiWidth() - MARGIN - BAR_W;
        g.fill(x - 1, TOP - 1, x + BAR_W + 1, TOP + BAR_H + 1, FRAME);
        g.fill(x, TOP, x + (int) Math.ceil(BAR_W * share), TOP + BAR_H, colour);
        String label = "flight";
        g.text(mc.font, label, x - 4 - mc.font.width(label), TOP - 2, colour, true);
    }
}
