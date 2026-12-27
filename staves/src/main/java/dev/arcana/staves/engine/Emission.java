package dev.arcana.staves.engine;

import java.util.List;

/**
 * One thing a cast produces: the spell, the modifiers that were active when it was drawn, when its payload goes
 * off (NONE for an ordinary spell; a "with trigger" spell's own trigger, or one an Add Trigger/Add Timer gave it)
 * and the emissions to fire then.
 */
public record Emission(SpellDef spell, Mods mods, TriggerKind trigger, List<Emission> payload) {
}
