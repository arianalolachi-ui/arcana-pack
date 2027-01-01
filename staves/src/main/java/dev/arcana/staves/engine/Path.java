package dev.arcana.staves.engine;

/** Ways a modifier can bend a projectile's flight. A shot can have several; each acts every tick, in this order. */
public enum Path {
    /** Swings from side to side around its line. */
    WEAVE,
    /** Turns a little at random all the time. */
    JITTER,
    /** Turns back on itself again and again, a little slower and higher each time. */
    PING_PONG,
    /** Always turning the same way, so it flies in a circle. */
    CIRCLE,
    /** Winds outward from where it was cast. */
    SPIRAL,
    /** Shies away from blocks close by. */
    AVOID_WALLS,
    /** Keeps a little above the ground when there is some below. */
    HOVER,
    /** Turns straight down shortly after it's cast, and speeds up. */
    DROP,
    /** Turns straight up shortly after it's cast, and speeds up. */
    CLIMB,
    /** Turns to the nearest foe in sight at launch, once. */
    AIM_AT_FOE,
    /** Turns away from the nearest foe. */
    FLEE_FOES,
    /** Turns sharply toward a foe, but only when it is close. */
    SEEK_CLOSE,
    /** Slow at first; turns toward the nearest foe ever harder and faster. */
    SEEK_HARDER,
    /** Drawn to a foe like iron to a magnet, also to one behind it: it brakes, and falls toward the foe. */
    PULLED,
    /** Turns to the nearest staff that nobody holds. */
    SEEK_STAFF,
    /** Turns to where its caster is aiming. */
    FOLLOW_AIM,
    /** Never climbs or falls. */
    LEVEL,
    /** Flies only along eighths of a turn: ahead, sideways, up, down and the diagonals. */
    EIGHTHS,
    /** Skips ahead at intervals, through whatever is in between. */
    BLINK,
    /** Circles its caster, through blocks. */
    ORBIT
}
