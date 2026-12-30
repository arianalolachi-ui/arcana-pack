package dev.arcana.staves.engine;

/**
 * What a spell does when the staff draws it.
 * Phase 1 implements PROJECTILE, MODIFIER and MULTICAST. The rest are reserved so the
 * engine and saved data do not need to change when they arrive (see docs/DESIGN.md).
 */
public enum SpellKind {
    PROJECTILE,
    MODIFIER,
    MULTICAST,
    /** Works on the staff's row itself, see {@link RowEffect}. */
    OTHER,
    UTILITY,
    AREA,
    /** Makes or changes a material and little else, see {@link Matter}. */
    MATERIAL,
    SUMMON,
    /** Works as long as its staff is held, and only passes the turn on when it is played, see {@link Passive}. */
    PASSIVE
}
