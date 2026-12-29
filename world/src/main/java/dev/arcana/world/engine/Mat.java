package dev.arcana.world.engine;

/** What a block of the descent is made of. The glue maps each to a block (registry/WorldBlocks). */
public enum Mat {
    AIR,
    /** The world's edge: nothing breaks it. */
    DENSE,
    // Starting area.
    TURF, SOIL,
    // First layer, the Old Diggings.
    DIG_EARTH, DIG_STONE, DIG_SEAM,
    // Second layer, the Cinder Pits.
    PIT_STONE, PIT_COAL, PIT_EMBER,
    // Things people left in the layers.
    BEAM, LAMP, PEDESTAL,
    // Rest rooms and portals.
    BRICK, TILE, REST_LAMP, PORTAL;

    private static final Mat[] ALL = values();

    static Mat of(byte b) {
        return ALL[b];
    }
}
