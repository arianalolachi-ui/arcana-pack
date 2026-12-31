package dev.arcana.world.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * One world of a run, worked out from its seed: starting area, layers and rest rooms, from top to bottom, and the wall of
 * cursed rock to its right. Parallel worlds are plans with other seeds.
 */
public final class RunPlan {

    /** The cave mouth opens in the hillside and slopes down into the first layer. */
    static final int MOUTH_X = 50;
    static final int MOUTH_END_X = 84;

    private final long seed;
    private final List<LayerPlan> layers = new ArrayList<>();
    private final List<RestRoom> rests = new ArrayList<>();
    private final LayerPlan.Tunnel mouth;
    private final Bottom bottom;

    public RunPlan(long seed) {
        this.seed = seed;
        for (int i = 0; i < Descent.LAYERS; i++) {
            layers.add(new LayerPlan(seed, i));
            rests.add(new RestRoom(i));
        }
        bottom = new Bottom(seed);
        double z = Descent.START_Z;
        mouth = new LayerPlan.Tunnel(new double[]{MOUTH_X, Descent.GROUND + 2.5, z}, new double[]{MOUTH_X + 12, 12, z},
                new double[]{MOUTH_END_X, -1, z}, 3.6);
    }

    public long seed() {
        return seed;
    }

    public LayerPlan layer(int i) {
        return layers.get(i);
    }

    public RestRoom rest(int i) {
        return rests.get(i);
    }

    /** Height of the ground (first free y) in the starting area: a gully between cliffs, with a hill to the right. */
    int ground(int x, int z) {
        double bump = Noise.at(seed + 7, x / 9.0, 0.5, z / 9.0);
        double hill = Math.clamp((x - 50) / 22.0, 0.0, 1.0);
        double side = Math.clamp((Math.abs(z - Descent.START_Z + 0.5) - 14) / 12.0, 0.0, 1.0);
        double end = Math.clamp((14 - x) / 10.0, 0.0, 1.0);
        double up = Math.max(hill, Math.max(side, end));
        double flat = Descent.GROUND + (Math.abs(x - Descent.START_X) < 4 ? 0 : 1.2 * bump);
        return (int) Math.floor(flat + up * up * (3 - 2 * up) * (22 + 5 * bump));
    }

    /**
     * The blocks of one chunk column of the world, or of the gap to its right.
     *
     * @param chunkX chunk inside the world, 0 at its left edge
     * @return one byte per block, the ordinal of its {@link Mat}: index {@code ((y - MIN_Y) * 16 + z) * 16 + x}
     */
    public byte[] column(int chunkX, int chunkZ) {
        byte[] out = new byte[16 * 16 * Descent.HEIGHT];
        int x0 = chunkX * 16;
        int z0 = chunkZ * 16;
        List<LayerPlan.Nearby> near = layers.stream().map(l -> l.nearby(x0, z0)).toList();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = x0 + dx;
                int z = z0 + dz;
                if (x < 0 || x >= Descent.WORLD_SPACING || z < 0 || z >= Descent.DEPTH) {
                    continue;
                }
                // Nothing breaks the front and the back; to the sides are the walls between the worlds. All go up to the top.
                Mat rim = z < Descent.RIM || z >= Descent.DEPTH - Descent.RIM ? Mat.DENSE
                        : x < Descent.RIM || x >= Descent.WIDTH - Descent.RIM ? Mat.CURSED : null;
                Bottom.Cave cave = rim != null ? null : bottom.cave(x, z);
                int ground = rim != null ? Descent.MAX_Y : ground(x, z);
                for (int y = Descent.MIN_Y; y < Math.min(Descent.MAX_Y, Math.max(ground, 0)); y++) {
                    out[index(dx, y, dz)] = (byte) (rim != null ? rim : inside(x, y, z, ground, near, cave)).ordinal();
                }
                if (rim == null) {
                    out[index(dx, Descent.MAX_Y - 1, dz)] = (byte) Mat.LID.ordinal();
                }
            }
        }
        // Lamps on either side of the cave mouth.
        for (int side : new int[]{-5, 4}) {
            int z = Descent.START_Z + side;
            set(out, x0, z0, MOUTH_X, ground(MOUTH_X, z), z, Mat.LAMP);
        }
        for (LayerPlan layer : layers) {
            for (LayerPlan.Deco d : layer.deco()) {
                set(out, x0, z0, d.x(), d.y(), d.z(), d.mat());
            }
            for (Spot p : layer.portals()) {
                pool(out, x0, z0, p);
            }
        }
        return out;
    }

    private Mat inside(int x, int y, int z, int ground, List<LayerPlan.Nearby> near, Bottom.Cave cave) {
        if (y >= 0) {
            double d = mouth.near(x + 0.5, y + 0.5, z + 0.5, 0) ? mouth.distance(x + 0.5, y + 0.5, z + 0.5) : 99;
            return d < 3.6 ? Mat.AIR : y == ground - 1 ? Mat.TURF : y >= ground - 4 ? Mat.SOIL : layers.getFirst().rock(x, y, z, near.getFirst());
        }
        for (int i = 0; i < Descent.LAYERS; i++) {
            if (y >= Descent.layerBottom(i)) {
                LayerPlan layer = layers.get(i);
                return layer.open(x, y, z, near.get(i)) ? Mat.AIR : y < Descent.layerBottom(i) + Descent.RIM ? Mat.DENSE
                        : layer.rock(x, y, z, near.get(i));
            }
            if (y >= Descent.restBottom(i)) {
                return rests.get(i).at(x, y, z);
            }
        }
        return y >= Bottom.BOTTOM ? bottom.at(x, y, z, cave) : Mat.DENSE;
    }

    /** A 3 by 3 pool set into the ground, with a brick edge and room to stand. */
    private static void pool(byte[] out, int x0, int z0, Spot p) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                set(out, x0, z0, p.x() + dx, p.y() - 2, p.z() + dz, Mat.BRICK);
                set(out, x0, z0, p.x() + dx, p.y() - 1, p.z() + dz, edge ? Mat.BRICK : Mat.PORTAL);
                for (int dy = 0; dy < 4; dy++) {
                    set(out, x0, z0, p.x() + dx, p.y() + dy, p.z() + dz, Mat.AIR);
                }
            }
        }
    }

    private static void set(byte[] out, int x0, int z0, int x, int y, int z, Mat mat) {
        int dx = x - x0;
        int dz = z - z0;
        if (dx >= 0 && dx < 16 && dz >= 0 && dz < 16) {
            out[index(dx, y, dz)] = (byte) mat.ordinal();
        }
    }

    private static int index(int dx, int y, int dz) {
        return ((y - Descent.MIN_Y) * 16 + dz) * 16 + dx;
    }

    /** Reads a block out of {@link #column}. */
    public static Mat read(byte[] column, int dx, int y, int dz) {
        return Mat.of(column[index(dx, y, dz)]);
    }
}
