package dev.arcana.world.engine;

import java.util.List;

/**
 * What tells one layer from the next: size, shape, what it is made of. Order and proportions follow Noita (sizes in its
 * map cells: 2, 2, 3, 2, 3, 3, 4); names, looks and numbers are ours.
 *
 * @param id         for saves; never change one
 * @param height     in blocks, 40 for each of Noita's cells
 * @param cols       rooms along x
 * @param rows       rooms from top to bottom
 * @param open       how much of its share of the space a room takes, 1 for the first layer
 * @param narrow     smallest radius of a tunnel
 * @param wide       largest radius of a tunnel
 * @param built      someone built it: square rooms with lined walls instead of caves
 * @param panelEvery in a built layer, every how many blocks a wall has a panel; 1 for a band all around
 * @param ground     most of the rock
 * @param patch      patches of it are this; in a built layer, the lining of the walls
 * @param accent     thin seams in the rock; in a built layer, the panels
 * @param post       what stands between floor and ceiling
 * @param posts      how many of those a room has at most
 * @param staffs     level of the staffs lying there
 */
public record LayerStyle(String id, String name, int height, int cols, int rows, double open, double narrow, double wide,
                         boolean built, int panelEvery, Mat ground, Mat patch, Mat accent, Mat post, int posts, Mat lamp,
                         int staffs) {

    public static final List<LayerStyle> ALL = List.of(
            new LayerStyle("diggings", "The Old Diggings", 80, 6, 4, 1.0, 2.4, 3.4, false, 0,
                    Mat.DIG_EARTH, Mat.DIG_STONE, Mat.DIG_SEAM, Mat.BEAM, 1, Mat.LAMP, 1),
            new LayerStyle("cinder_pits", "The Cinder Pits", 80, 6, 4, 1.0, 2.4, 3.4, false, 0,
                    Mat.PIT_STONE, Mat.PIT_COAL, Mat.PIT_EMBER, Mat.BEAM, 1, Mat.LAMP, 2),
            // Tall, with wide falls between the caves.
            new LayerStyle("rime_caverns", "The Rime Caverns", 120, 5, 5, 1.1, 2.8, 4.2, false, 0,
                    Mat.RIME_ROCK, Mat.RIME_SNOW, Mat.RIME_ICE, Mat.RIME_ICE, 2, Mat.LAMP, 2),
            // Plated rooms in a row, close together.
            new LayerStyle("raiders_hold", "The Raiders' Hold", 80, 6, 4, 1.0, 2.4, 3.0, true, 5,
                    Mat.HOLD_ROCK, Mat.HOLD_PLATE, Mat.HOLD_PANEL, Mat.HOLD_PLATE, 1, Mat.HOLD_LAMP, 3),
            // The most open of the caves.
            new LayerStyle("rootwild", "The Rootwild", 120, 5, 4, 1.25, 3.0, 4.2, false, 0,
                    Mat.WILD_SOIL, Mat.WILD_MOSS, Mat.WILD_BLOOM, Mat.WILD_TRUNK, 3, Mat.WILD_BLOOM, 4),
            new LayerStyle("brass_works", "The Brass Works", 120, 5, 6, 1.0, 2.4, 3.2, true, 4,
                    Mat.WORKS_ROCK, Mat.WORKS_BRASS, Mat.WORKS_VAT, Mat.WORKS_BRASS, 2, Mat.HOLD_LAMP, 5),
            // Long, high halls.
            new LayerStyle("silent_halls", "The Silent Halls", 160, 4, 6, 1.1, 2.8, 3.6, true, 1,
                    Mat.HALL_STONE, Mat.HALL_BRICK, Mat.HALL_GILT, Mat.HALL_BRICK, 4, Mat.HALL_LAMP, 6));
}
