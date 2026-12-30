package dev.arcana.world.client;

import dev.arcana.world.engine.Tally;
import dev.arcana.world.network.NewRunPayload;
import dev.arcana.world.network.RunOverPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Nobody is left alive, or the run is won: what it came to, and what now. Only a new run or leaving the game closes it. */
public final class RunOverScreen extends Screen {

    private static final int BUTTON_WIDTH = 150;
    private static final int GAP = 10;
    private static final int LINE = 14;
    private static final int TITLE_SCALE = 2;
    /** The buttons wait this long, so that nobody presses one in the middle of a fight. */
    private static final int WAKE_TICKS = 20;
    private static final int TOP = 0xE0100A18;
    private static final int BOTTOM = 0xF0301018;
    private static final int TITLE = 0xFFFFC9A8;
    private static final int WON_TOP = 0xC0402A08;
    private static final int WON_BOTTOM = 0xE0A8741C;
    private static final int WON_TITLE = 0xFFFFF0B0;
    private static final int WON_GREY = 0xFFF0D8A0;
    private static final int GREY = 0xFFA8A0B4;
    private static final int WHITE = 0xFFFFFFFF;

    private record Row(String what, String howMuch) {
    }

    private final boolean won;
    private final List<Row> rows;
    private int age;
    private Button newRun;
    private Button quit;

    private RunOverScreen(boolean won, Tally tally) {
        super(Component.literal(won ? "The Work is complete" : "Every player has perished"));
        this.won = won;
        rows = List.of(new Row("Deepest", tally.area().name() + ", " + tally.depth() + " blocks down"),
                new Row("Time", tally.time()),
                new Row("Enemies killed", String.valueOf(tally.kills())),
                new Row("Gold", String.valueOf(tally.gold())));
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RunOverPayload.TYPE, (payload, context) -> {
            Minecraft mc = context.client();
            boolean open = mc.gui.screen() instanceof RunOverScreen;
            if (payload.over() && !open) {
                mc.gui.setScreen(new RunOverScreen(payload.won(), payload.tally()));
            } else if (!payload.over() && open) {
                mc.gui.setScreen(null);
            }
        });
    }

    @Override
    protected void init() {
        int y = top() + 3 * LINE + rows.size() * LINE + LINE;
        newRun = addRenderableWidget(Button.builder(Component.literal("New run"), b -> {
            ClientPlayNetworking.send(new NewRunPayload());
            b.active = false; // the server closes the screen
        }).bounds(width / 2 - BUTTON_WIDTH - GAP / 2, y, BUTTON_WIDTH, 20).build());
        quit = addRenderableWidget(Button.builder(Component.literal("Quit to menu"),
                        b -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE))
                .bounds(width / 2 + GAP / 2, y, BUTTON_WIDTH, 20).build());
        newRun.active = quit.active = age >= WAKE_TICKS;
    }

    private int top() {
        return Math.max(10, height / 2 - 75);
    }

    @Override
    public void tick() {
        if (++age == WAKE_TICKS) {
            newRun.active = quit.active = true;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        g.fillGradient(0, 0, width, height, won ? WON_TOP : TOP, won ? WON_BOTTOM : BOTTOM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int y = top();
        g.pose().pushMatrix();
        g.pose().scale(TITLE_SCALE, TITLE_SCALE);
        g.centeredText(font, title, width / 2 / TITLE_SCALE, y / TITLE_SCALE, won ? WON_TITLE : TITLE);
        g.pose().popMatrix();
        y += 3 * LINE;
        for (Row row : rows) {
            g.text(font, row.what, width / 2 - GAP - font.width(row.what), y, won ? WON_GREY : GREY);
            g.text(font, row.howMuch, width / 2 + GAP, y, WHITE);
            y += LINE;
        }
        // Whoever hosts takes the world with them when they go.
        if (minecraft.hasSingleplayerServer() && minecraft.getConnection() != null
                && minecraft.getConnection().getOnlinePlayers().size() > 1) {
            g.centeredText(font, "You are the host: if you quit, everyone is disconnected.", width / 2, y + LINE + 28, GREY);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
