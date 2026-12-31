package dev.arcana.bestiary.client;

import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.engine.Toughness.Whose;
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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How much health enemies and bosses have in this world. Opened from the pause menu: the host moves the two sliders, the others see them. */
public final class EnemyHealthScreen extends Screen {

    private static final int WIDE = 204;
    private static final int LINE = 12;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB0B0B0;
    private static final List<String> SAYS = List.of("For this world. 1x is normal, however many of you", "play. Those already here keep their share of", "health. Gold stays the same.");

    /** What the server said last. */
    private static EnemyHealth.Shown shown = new EnemyHealth.Shown(Toughness.NORMAL, Toughness.NORMAL, false);

    private final Screen parent;
    private final List<Slider> sliders = new ArrayList<>();
    /** What they have moved, and the server doesn't know yet. */
    private final Map<Whose, Integer> unsent = new EnumMap<>(Whose.class);

    private EnemyHealthScreen(Screen parent) {
        super(Component.literal("Enemy health"));
        this.parent = parent;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(EnemyHealth.Shown.TYPE, (payload, context) -> {
            shown = payload;
            if (context.client().gui.screen() instanceof EnemyHealthScreen open) {
                open.sliders.forEach(Slider::show);
            }
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof PauseScreen pause) || !pause.showsPauseMenu() || !ClientPlayNetworking.canSend(EnemyHealth.Wanted.TYPE)) {
                return;
            }
            // Who may change it can have changed too, by an operator's hand.
            ClientPlayNetworking.send(EnemyHealth.Wanted.ask());
            List<AbstractWidget> widgets = Screens.getWidgets(screen);
            int below = widgets.stream().mapToInt(w -> w.getY() + w.getHeight()).max().orElse(height / 2);
            widgets.add(Button.builder(Component.literal("Enemy health..."), b -> mc.gui.setScreen(new EnemyHealthScreen(screen)))
                    .bounds((width - WIDE) / 2, Math.min(height - 20, below + 4), WIDE, 20).build());
        });
    }

    @Override
    protected void init() {
        int y = height / 2 - 10;
        sliders.clear(); // the window changed its size
        for (Whose whose : Whose.values()) {
            sliders.add(addRenderableWidget(new Slider(whose, (width - WIDE) / 2, y)));
            y += 24;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds((width - WIDE) / 2, y + 20, WIDE, 20).build());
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
            g.centeredText(font, "Only the host can change this.", width / 2, height / 2 + 42, GREY);
        }
    }

    @Override
    public void removed() {
        // Once, and not at every step on the way. Only what was moved: the other one may have been changed by somebody else.
        unsent.forEach((whose, quarters) -> ClientPlayNetworking.send(new EnemyHealth.Wanted(whose == Whose.BOSSES, quarters)));
        unsent.clear();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** Snaps to the quarters. */
    private final class Slider extends AbstractSliderButton {

        private final Whose whose;

        Slider(Whose whose, int x, int y) {
            super(x, y, WIDE, 20, Component.empty(), 0.0);
            this.whose = whose;
            show();
        }

        void show() {
            active = shown.mayChange();
            value = at(unsent.getOrDefault(whose, shown.of(whose))); // what they are choosing stays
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
            setMessage(Component.literal(whose.title() + ": " + Toughness.label(quarters())));
        }

        @Override
        protected void applyValue() {
            int wanted = quarters();
            value = at(wanted);
            if (wanted != unsent.getOrDefault(whose, shown.of(whose))) {
                unsent.put(whose, wanted);
            }
        }
    }
}
