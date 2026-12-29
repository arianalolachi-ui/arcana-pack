package dev.arcana.bestiary.compat;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.staves.cast.BoltHit;
import dev.arcana.staves.rules.Kick;

/** What the bestiary and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    private StavesHooks() {
    }

    public static void init() {
        // A bolt knows where it struck, which makes head shots possible.
        HitRules.hitPoints = source -> source instanceof BoltHit bolt ? bolt.at() : null;
        // A kick sends an enemy's bomb back.
        Kick.EXTRAS.add(Shots::kick);
    }
}
