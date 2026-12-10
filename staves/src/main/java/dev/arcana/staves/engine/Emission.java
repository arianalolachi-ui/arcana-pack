package dev.arcana.staves.engine;

import java.util.List;

/**
 * One thing a cast produces: the spell, the modifiers that were active when it was drawn, and
 * (for "with trigger" spells) the emissions to fire when the trigger happens.
 */
public record Emission(SpellDef spell, Mods mods, List<Emission> payload) {
}
