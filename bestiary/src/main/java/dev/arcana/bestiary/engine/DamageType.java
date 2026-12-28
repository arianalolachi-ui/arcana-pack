package dev.arcana.bestiary.engine;

/** What a hit is made of. Each creature multiplies each kind by its own factor (see {@link Resistances}). */
public enum DamageType {
    MELEE,
    PROJECTILE,
    EXPLOSION,
    FIRE,
    FALL,
    /** Anything else (drowning, commands...). */
    OTHER
}
