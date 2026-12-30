package dev.arcana.materials.compat;

import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.staves.cast.Conditions;
import dev.arcana.staves.engine.Condition;

/** What the materials and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    /** How much of a creature one hit covers. */
    private static final double SPLASH = 0.5;

    private StavesHooks() {
    }

    public static void init() {
        // Some spells land critical hits on creatures with a certain stain, or put one on them.
        Conditions.set((creature, condition) -> {
            Stain stain = stain(condition);
            return stain != null && StainEffects.of(creature).has(stain);
        }, (creature, condition) -> {
            Stain stain = stain(condition);
            if (stain != null) {
                StainEffects.splash(creature, stain, SPLASH);
            }
        });
    }

    private static Stain stain(Condition condition) {
        return switch (condition) {
            case WET -> Stain.SOAKED;
            case OILY -> Stain.OILY;
            case BLOODY -> Stain.BLOODIED;
            case OOZY -> Stain.OOZY;
            case BLIGHTED -> Stain.BLIGHTED;
            case BURNING -> null; // the staves mod sees fire itself
        };
    }
}
