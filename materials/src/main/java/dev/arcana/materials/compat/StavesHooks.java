package dev.arcana.materials.compat;

import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.staves.cast.Conditions;

/** What the materials and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    private StavesHooks() {
    }

    public static void init() {
        // Some spells land critical hits on creatures with a certain stain.
        Conditions.set((creature, condition) -> switch (condition) {
            case WET -> StainEffects.of(creature).has(Stain.SOAKED);
            case OILY -> StainEffects.of(creature).has(Stain.OILY);
            case BLOODY -> StainEffects.of(creature).has(Stain.BLOODIED);
            case BURNING -> false; // the staves mod sees fire itself
        });
    }
}
