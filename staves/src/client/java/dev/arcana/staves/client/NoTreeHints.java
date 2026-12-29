package dev.arcana.staves.client;

import dev.arcana.staves.rules.MinecraftFeatures;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.tutorial.TutorialSteps;

import java.util.Set;

/**
 * A new player's hints end after how to move and look: finding a tree, punching it and crafting planks don't work here
 * (rules/MinecraftFeatures). The game keeps the last hint shown in its options, as it does by itself.
 */
public final class NoTreeHints {

    private static final Set<TutorialSteps> ABOUT_CRAFTING =
            Set.of(TutorialSteps.FIND_TREE, TutorialSteps.PUNCH_TREE, TutorialSteps.CRAFT_PLANKS);

    private NoTreeHints() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && ABOUT_CRAFTING.contains(mc.options.tutorialStep)
                    && !MinecraftFeatures.areOn(mc.player)) {
                mc.getTutorial().setStep(TutorialSteps.NONE);
            }
        });
    }
}
