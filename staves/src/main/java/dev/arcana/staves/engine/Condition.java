package dev.arcana.staves.engine;

/** A state a creature can be in that makes some hits on it critical. */
public enum Condition {
    BURNING,
    WET,
    OILY,
    BLOODY,
    OOZY,
    BLIGHTED,
    /** Covered in spirits. */
    TIPSY
}
