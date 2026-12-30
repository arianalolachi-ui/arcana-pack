package dev.arcana.world.engine;

/**
 * A named part of the descent, for telling players where they are and for what happens the first time they get there.
 * As in Noita all rest rooms are one area.
 *
 * @param id for saves
 */
public record Area(String id, String name) {

    public static final Area GULLY = new Area("gully", "The Gully");
    public static final Area REST_ROOM = new Area("rest_room", "A Rest Room");

    /** What to call it in one of the run's worlds. */
    public String nameIn(int world) {
        int far = Math.abs(world);
        return far == 0 ? name : name + ", " + (far == 1 ? "one world" : far + " worlds") + (world < 0 ? " west" : " east");
    }

    /** Where this height of a run belongs. */
    public static Area at(double y) {
        if (y >= 0) {
            return GULLY;
        }
        for (int i = 0; i < Descent.LAYERS; i++) {
            if (y >= Descent.layerBottom(i)) {
                LayerStyle style = LayerStyle.ALL.get(i);
                return new Area(style.id(), style.name());
            }
            if (y >= Descent.restBottom(i)) {
                return REST_ROOM;
            }
        }
        return REST_ROOM;
    }
}
