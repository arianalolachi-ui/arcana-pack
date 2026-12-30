package dev.arcana.staves.engine;

/** What a hit can leave on a creature for a while. All but the first make it take more damage of one sort. */
public enum Curse {
    /** Loses health bit by bit; each further one makes it lose more. */
    WASTING,
    BOLTS,
    BLASTS,
    KICKS,
    SPARKS
}
