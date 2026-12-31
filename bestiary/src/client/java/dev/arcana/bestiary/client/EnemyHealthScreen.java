package dev.arcana.bestiary.client;

import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.health.EnemyHealth;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** How much health enemies have in this world. Opened from the pause menu: the host moves the slider, the others see it. */
public final class EnemyHealthScreen extends Screen {

    private static final int WIDE = 204;
    private static final int LINE = 12;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB0B0B0;
    private static final List<String> SAYS = List.of("For this world, bosses included. 1x is normal,",
            "however many of you play. Enemies already here", "keep their share of health. Gold stays the same.");

    /** What the server said last. */
    private static EnemyHealth.Shown shown = new EnemyHealth.Shown(Toughness.NORMAL, false);

    private final Screen parent;
    private Slider slider;
    /** They have moved it, and the server doesn't know yet. */
    private boolean unsent;

    private EnemyHealthScreen(Screen parent) {
        super(Component.literal("Enemy health"));
        this.parent = parent;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(EnemyHealth.Shown.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof EnemyHealthScreen open) {
                if (open.unsent) {
                    return; // they are choosing: theirs is sent in a moment, and answered
                }
                shown = payload;
                open.slider.show();
            }
            shown = payload;
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof PauseScreen pause) || !pause.showsPauseMenu() || !ClientPlayNetworking.canSend(EnemyHealth.Wanted.TYPE)) {
                return;
            }
            // Who may change it can have changed too, by an operator's hand.
            ClientPlayNetworking.send(new EnemyHealth.Wanted(EnemyHealth.Wanted.ASK));
            List<AbstractWidget> widgets = Screens.getWidgets(screen);
            int below = widgets.stream().mapToInt(w -> w.getY() + w.getHeight()).max().orElse(height / 2);
            widgets.add(Button.builder(Component.literal("Enemy health..."), b -> mc.gui.setScreen(new EnemyHealthScreen(screen)))
                    .bounds((width - WIDE) / 2, Math.min(height - 20, below + 4), WIDE, 20).build());
        });
    }

    @Override
    protected void init() {
        int y = height / 2 - 10;
        slider = addRenderableWidget(new Slider((width - WIDE) / 2, y));
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds((width - WIDE) / 2, y + 44, WIDE, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int y = height / 2 - 72;
        g.centeredText(font, title, width / 2, y, WHITE);
        for (int i = 0; i < SAYS.size(); i++) {
            g.centeredText(font, SAYS.get(i), width / 2, y + 20 + i * LINE, GREY);
        }
        if (!shown.mayChange()) {
            g.centeredText(font, "Only the host can change this.", width / 2, height / 2 + 18, GREY);
        }
    }

    @Override
    public void removed() {
        if (unsent) { // once, and not at every step on the way
            unsent = false;
            ClientPlayNetworking.send(new EnemyHealth.Wanted(shown.quarters()));
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** Snaps to the quarters. */
    private final class Slider extends AbstractSliderButton {

        Slider(int x, int y) {
            super(x, y, WIDE, 20, Component.empty(), 0.0);
            show();
        }

        void show() {
            active = shown.mayChange();
            value = at(shown.quarters());
            updateMessage();
        }

        private static double at(int quarters) {
            return (quarters - Toughness.NORMAL) / (double) (Toughness.MOST - Toughness.NORMAL);
        }

        private int quarters() {
            return Toughness.NORMAL + (int) Math.round(value * (Toughness.MOST - Toughness.NORMAL));
        }

        @Override
        protected void setValue(double to) {
            // The arrow keys move it by less than a step: they go to the next one.
            double pixel = 1.0 / (getWidth() - 8);
            double step = at(Toughness.NORMAL + 1);
            super.setValue(Math.abs(Math.abs(to - value) - pixel) < 1.0e-9 ? value + Math.signum(to - value) * step : to);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Enemy health: " + Toughness.label(quarters())));
        }

        @Override
        protected void applyValue() {
            int wanted = quarters();
            value = at(wanted);
            if (wanted != shown.quarters()) {
                shown = new EnemyHealth.Shown(wanted, shown.mayChange());
                unsent = true;
            }
        }
    }
}
