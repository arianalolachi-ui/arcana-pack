package dev.arcana.world.engine;

/** What a block of the descent is made of. The glue maps each to a block (registry/WorldBlocks). */
public enum Mat {
    AIR,
    /** The world's edge: nothing breaks it. */
    DENSE,
    /** The wall between two parallel worlds: it hurts whoever is near, and only the strongest digging gets through. */
    CURSED,
    // Starting area.
    TURF, SOIL,
    // First layer, the Old Diggings.
    DIG_EARTH, DIG_STONE, DIG_SEAM,
    // Second layer, the Cinder Pits.
    PIT_STONE, PIT_COAL, PIT_EMBER,
    // Third, the Rime Caverns.
    RIME_ROCK, RIME_SNOW, RIME_ICE,
    // Fourth, the Raiders' Hold.
    HOLD_ROCK, HOLD_PLATE, HOLD_PANEL, HOLD_LAMP,
    // Fifth, the Rootwild.
    WILD_SOIL, WILD_MOSS, WILD_BLOOM, WILD_TRUNK,
    // Sixth, the Brass Works.
    WORKS_ROCK, WORKS_BRASS, WORKS_VAT,
    // Seventh, the Silent Halls.
    HALL_STONE, HALL_BRICK, HALL_GILT, HALL_LAMP,
    // Below the last layer: the cave, what was built in it, the machine of the last chamber, and what it turns that into.
    KILN_ROCK, KILN_STONE, LAVA, ATHANOR, WORK_GOLD,
    // Things people left in the layers.
    BEAM, LAMP, PEDESTAL,
    // Rest rooms and portals.
    BRICK, TILE, REST_LAMP, WAKING_STONE, PORTAL,
    /** Bricks that fill a way up: soft enough to dig. */
    LOOSE_BRICK,
    GOLD_GLYPH, GREEN_GLYPH, CHAIN, VINE, SILT, WATER, CRYSTAL_STAND,
    /** Three blocks each. The one near the entrance looks east into the room, the one before the exit west, towards whoever comes. */
    STAFF_STATUE_LOW, STAFF_STATUE_MIDDLE, STAFF_STATUE_TOP, GLOBE_STATUE_LOW, GLOBE_STATUE_MIDDLE, GLOBE_STATUE_TOP,
    /** Keeps worms away while it is whole. */
    WORM_CRYSTAL,
    /** Over the starting area: nobody sees it, and nobody gets over the walls. */
    LID;

    private static final Mat[] ALL = values();

    static Mat of(byte b) {
        return ALL[b];
    }
}
