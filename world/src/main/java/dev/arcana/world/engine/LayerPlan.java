package dev.arcana.world.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * One layer of caves: rooms on a loose grid, tunnels that join them all, and what waits inside. Worked out once from
 * the seed; which blocks are open is then a question to {@link #open}.
 *
 * <p>All rooms hang together: the tunnels start as a random spanning tree and get a few extra links for loops. So
 * everything can be reached without digging (with levitation for the ways up).
 */
public final class LayerPlan {

    private static final int LANES = 2;
    private static final double EXTRA_LINKS = 0.25;

    // How often a spot has something, from the top (first number) to the bottom of a layer. Noita's layers fill up the
    // same way; the numbers are ours.
    private static final double SMALL_TOP = 0.30;
    private static final double SMALL_BOTTOM = 1.0;
    private static final double BIG_BOTTOM = 0.55;
    private static final double STAFF_CHANCE = 0.14;
    private static final double HEART_CHANCE = 0.03;
    /** For each room, by layer. As in Noita: often in the first and third layer, hardly ever in the second. */
    private static final double[] FLASK_CHANCE = {0.13, 0.02, 0.09, 0.03, 0.03, 0.04, 0.05};
    private static final double LAMP_CHANCE = 0.75;
    private static final double TUNNEL_LAMP_CHANCE = 0.7;
    private static final double BEAM_CHANCE = 0.45;

    // The first layer's share of space for one room, which room sizes are given for.
    private static final double ROOM_W = 25.0;
    private static final double ROOM_H = 18.0;
    /** How thick the walls of a built layer are lined. */
    private static final double LINING = 2.0;

    /** Flat-bottomed ellipsoid, or a box in a built layer: {@code floor} is its first free y. */
    public record Room(double x, double y, double z, double rx, double ry, double rz, int floor, int row) {

        /** Whether a point is in the box, or no further than this from it. */
        boolean inBox(double px, double py, double pz, double slack) {
            return Math.abs(px - x) < rx + slack && Math.abs(pz - z) < rz + slack
                    && py > floor - slack && py < y + 0.8 * ry + slack;
        }
    }

    /** Joins two rooms (or the entrance and a room), bent in the middle. */
    record Tunnel(double[] from, double[] mid, double[] to, double radius) {
        boolean near(double x, double y, double z, double slack) {
            return within(1, y, radius + slack) && within(0, x, radius + slack) && within(2, z, radius + slack);
        }

        boolean nearColumn(double x, double z, double slack) {
            return within(0, x, radius + slack) && within(2, z, radius + slack);
        }

        private boolean within(int i, double v, double r) {
            return v >= Math.min(from[i], Math.min(mid[i], to[i])) - r
                    && v <= Math.max(from[i], Math.max(mid[i], to[i])) + r;
        }

        double distance(double x, double y, double z) {
            return Math.sqrt(Math.min(toSegment(from, mid, x, y, z), toSegment(mid, to, x, y, z)));
        }

        private static double toSegment(double[] a, double[] b, double x, double y, double z) {
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double dz = b[2] - a[2];
            double len = dx * dx + dy * dy + dz * dz;
            double t = len == 0 ? 0 : ((x - a[0]) * dx + (y - a[1]) * dy + (z - a[2]) * dz) / len;
            t = Math.clamp(t, 0.0, 1.0);
            double ex = a[0] + t * dx - x;
            double ey = a[1] + t * dy - y;
            double ez = a[2] + t * dz - z;
            return ex * ex + ey * ey + ez * ez;
        }
    }

    /** A block placed on top of the carved caves. */
    record Deco(int x, int y, int z, Mat mat) {
    }

    public final int layer;
    private final LayerStyle style;
    private final long seed;
    private final int top;
    private final int bottom;
    private final List<Room> rooms = new ArrayList<>();
    private final List<Tunnel> tunnels = new ArrayList<>();
    private final List<Spot> spots = new ArrayList<>();
    private final List<Spot> portals = new ArrayList<>();
    private final List<Deco> deco = new ArrayList<>();
    /** Floor places in use, so that nothing stands on something else. */
    private final List<int[]> taken = new ArrayList<>();

    LayerPlan(long runSeed, int layer) {
        this.layer = layer;
        style = LayerStyle.ALL.get(layer);
        seed = Rand.mix(runSeed, 100 + layer);
        top = Descent.layerTop(layer);
        bottom = Descent.layerBottom(layer);
        Rand r = new Rand(seed);
        placeRooms(r);
        joinRooms(r);
        Room first = openEntrance(r);
        choosePortals(first);
        furnish(r, first);
        lightTunnels(r);
        putFlasks(new Rand(Rand.mix(seed, 7)));
    }

    /** x of the hole in the layer's ceiling; its z is the middle. */
    public int entranceX() {
        return layer == 0 ? RunPlan.MOUTH_END_X : (RestRoom.SHAFT_X0 + RestRoom.SHAFT_X1) / 2;
    }

    public List<Room> rooms() {
        return Collections.unmodifiableList(rooms);
    }

    public List<Spot> spots() {
        return Collections.unmodifiableList(spots);
    }

    /** The ways down to the rest room: middle of a 3 by 3 pool, {@code y} is the first free block above it. */
    public List<Spot> portals() {
        return Collections.unmodifiableList(portals);
    }

    List<Deco> deco() {
        return deco;
    }

    private void placeRooms(Rand r) {
        double w = (double) (Descent.WIDTH - 2 * Descent.RIM) / style.cols();
        double h = (double) (style.height() - 2 * Descent.RIM) / style.rows();
        double d = (double) (Descent.DEPTH - 2 * Descent.RIM) / LANES;
        for (int row = 0; row < style.rows(); row++) {
            for (int col = 0; col < style.cols(); col++) {
                for (int lane = 0; lane < LANES; lane++) {
                    double rx = r.between(6.5, 11.5) * style.open() * w / ROOM_W;
                    double ry = r.between(4.5, 7.0) * style.open() * h / ROOM_H;
                    double rz = r.between(6.0, 10.0) * style.open();
                    double x = Descent.RIM + (col + r.between(0.35, 0.65)) * w;
                    double y = bottom + Descent.RIM + (row + r.between(0.42, 0.58)) * h;
                    double z = Descent.RIM + (lane + r.between(0.4, 0.6)) * d;
                    int floor = (int) Math.floor(y - 0.5 * ry);
                    rooms.add(new Room(x, y, z, rx, ry, rz, floor, row));
                }
            }
        }
    }

    private int index(int col, int row, int lane) {
        return (row * style.cols() + col) * LANES + lane;
    }

    private record Link(int a, int b, double order) {
    }

    private void joinRooms(Rand r) {
        List<Link> links = new ArrayList<>();
        for (int row = 0; row < style.rows(); row++) {
            for (int col = 0; col < style.cols(); col++) {
                for (int lane = 0; lane < LANES; lane++) {
                    int here = index(col, row, lane);
                    if (col + 1 < style.cols()) {
                        links.add(new Link(here, index(col + 1, row, lane), r.next()));
                    }
                    if (lane + 1 < LANES) {
                        links.add(new Link(here, index(col, row, lane + 1), r.next()));
                    }
                    if (row + 1 < style.rows()) {
                        // Ways up and down are rarer, so a layer reads as floors.
                        links.add(new Link(here, index(col, row + 1, lane), 0.35 + r.next()));
                    }
                }
            }
        }
        links.sort(Comparator.comparingDouble(Link::order));
        int[] group = new int[rooms.size()];
        for (int i = 0; i < group.length; i++) {
            group[i] = i;
        }
        for (Link link : links) {
            int a = find(group, link.a);
            int b = find(group, link.b);
            boolean joins = a != b;
            if (joins || r.chance(EXTRA_LINKS)) {
                group[a] = b;
                tunnels.add(tunnel(r, rooms.get(link.a), rooms.get(link.b)));
            }
        }
    }

    private static int find(int[] group, int i) {
        while (group[i] != i) {
            group[i] = group[group[i]];
            i = group[i];
        }
        return i;
    }

    private Tunnel tunnel(Rand r, Room a, Room b) {
        double[] from = {a.x, a.floor + 2.0, a.z};
        double[] to = {b.x, b.floor + 2.0, b.z};
        double[] mid = new double[3];
        for (int i = 0; i < 3; i++) {
            mid[i] = (from[i] + to[i]) / 2 + r.between(-3.5, 3.5);
        }
        return new Tunnel(from, mid, to, r.between(style.narrow(), style.wide()));
    }

    /** From the hole in the ceiling to the nearest room of the top row. */
    private Room openEntrance(Rand r) {
        double x = entranceX();
        double z = Descent.DEPTH / 2.0;
        Room first = rooms.stream().filter(room -> room.row == style.rows() - 1)
                .min(Comparator.comparingDouble(room -> Math.hypot(room.x - x, room.z - z))).orElseThrow();
        double[] from = {x, top + 1, z};
        double[] mid = {x, top - 7, z};
        double[] to = {first.x, first.floor + 2.0, first.z};
        tunnels.add(new Tunnel(from, mid, to, 3.0));
        return first;
    }

    /** Two of them in the bottom row, far from the entrance and from each other. */
    private void choosePortals(Room first) {
        List<Room> low = rooms.stream().filter(room -> room.row == 0)
                .sorted(Comparator.comparingDouble(room -> -Math.abs(room.x - first.x))).toList();
        Room a = low.getFirst();
        Room b = low.stream().filter(room -> Math.abs(room.x - a.x) > 45)
                .max(Comparator.comparingDouble(room -> Math.abs(room.x - first.x))).orElseThrow();
        for (Room room : List.of(a, b)) {
            portals.add(new Spot(null, portals.size(), (int) room.x, room.floor, (int) room.z, 0));
        }
    }

    private void furnish(Rand r, Room first) {
        for (Room room : rooms) {
            double depth = Math.clamp((top - room.y) / style.height(), 0.0, 1.0);
            boolean safe = room == first;
            int tries = 1 + r.below(3);
            for (int i = 0; i < tries; i++) {
                double p = SMALL_TOP + (SMALL_BOTTOM - SMALL_TOP) * depth;
                addSpot(r, room, Spot.Kind.SMALL, !safe && r.chance(p));
            }
            addSpot(r, room, Spot.Kind.BIG, !safe && r.chance(BIG_BOTTOM * depth));
            addSpot(r, room, Spot.Kind.STAFF, r.chance(STAFF_CHANCE));
            addSpot(r, room, Spot.Kind.HEART, r.chance(HEART_CHANCE));
            for (int i = 0; i < 2; i++) {
                int[] at = safe || r.chance(LAMP_CHANCE) ? place(r, room) : null;
                if (at != null) {
                    deco.add(new Deco(at[0], at[1], at[2], style.lamp()));
                }
            }
            for (int i = 0; i < style.posts(); i++) {
                int[] at = r.chance(BEAM_CHANCE) ? place(r, room) : null;
                for (int y = room.floor; at != null && y < room.floor + 24 && open(at[0], y, at[2]); y++) {
                    deco.add(new Deco(at[0], y, at[2], style.post()));
                }
            }
        }
    }

    /** Last and with numbers of their own, so that they change nothing else in a layer. */
    private void putFlasks(Rand r) {
        for (Room room : rooms) {
            addSpot(r, room, Spot.Kind.FLASK, r.chance(FLASK_CHANCE[layer]));
        }
    }

    /** A lamp on the ground halfway along most tunnels, and always below the entrance. */
    private void lightTunnels(Rand r) {
        for (Tunnel t : tunnels) {
            if (t.mid[0] != entranceX() && !r.chance(TUNNEL_LAMP_CHANCE)) {
                continue;
            }
            int x = (int) Math.floor(t.mid[0]);
            int y = (int) Math.floor(t.mid[1]);
            int z = (int) Math.floor(t.mid[2] + (r.chance(0.5) ? 1.5 : -1.5));
            for (int down = 0; down < 6 && open(x, y - 1, z); down++) {
                y--;
            }
            if (open(x, y, z) && !open(x, y - 1, z) && notTaken(x, y, z)) {
                taken.add(new int[]{x, y, z});
                deco.add(new Deco(x, y, z, style.lamp()));
            }
        }
    }

    private void addSpot(Rand r, Room room, Spot.Kind kind, boolean wanted) {
        if (!wanted) {
            return;
        }
        int[] at = place(r, room);
        if (at == null) {
            return;
        }
        int y = at[1];
        if (kind == Spot.Kind.STAFF || kind == Spot.Kind.FLASK) {
            deco.add(new Deco(at[0], y, at[2], Mat.PEDESTAL));
            y++;
        }
        spots.add(new Spot(kind, spots.size(), at[0], y, at[2], r.nextLong()));
    }

    /** A free place on the room's floor, away from cursed rock, with ground below and air above; or null if there is none. */
    private int[] place(Rand r, Room room) {
        for (int i = 0; i < 14; i++) {
            double angle = r.between(0, 2 * Math.PI);
            double out = r.between(0.2, 0.7);
            int x = (int) Math.floor(room.x + Math.cos(angle) * out * room.rx);
            int z = (int) Math.floor(room.z + Math.sin(angle) * out * room.rz);
            int y = room.floor;
            boolean hurts = Descent.cursed(x - 0.5) || Descent.cursed(x + 1.5);
            if (!hurts && free(x, y, z) && notTaken(x, y, z)) {
                int[] at = {x, y, z};
                taken.add(at);
                return at;
            }
        }
        return null;
    }

    private boolean free(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (open(x + dx, y - 1, z + dz)) {
                    return false;
                }
            }
        }
        return open(x, y, z) && open(x, y + 1, z) && open(x, y + 2, z);
    }

    private boolean notTaken(int x, int y, int z) {
        return taken.stream().noneMatch(t -> Math.abs(t[0] - x) + Math.abs(t[2] - z) < 3 && Math.abs(t[1] - y) < 5)
                && portals.stream().noneMatch(p -> Math.abs(p.x() - x) < 5 && Math.abs(p.z() - z) < 5
                && Math.abs(p.y() - y) < 5);
    }

    /** True where the caves are, for a y inside this layer. */
    public boolean open(int x, int y, int z) {
        return open(x, y, z, rooms, tunnels);
    }

    /** The rooms and tunnels that can touch a chunk, so that filling it asks only those. */
    record Nearby(List<Room> rooms, List<Tunnel> tunnels) {
    }

    Nearby nearby(int x0, int z0) {
        double x = x0 + 8;
        double z = z0 + 8;
        return new Nearby(
                rooms.stream().filter(r -> Math.abs(r.x - x) < r.rx * 1.2 + 8 && Math.abs(r.z - z) < r.rz * 1.2 + 8).toList(),
                tunnels.stream().filter(t -> t.nearColumn(x, z, 8.8)).toList());
    }

    boolean open(int x, int y, int z, Nearby near) {
        return open(x, y, z, near.rooms, near.tunnels);
    }

    private boolean open(int x, int y, int z, List<Room> rooms, List<Tunnel> tunnels) {
        if (x < Descent.RIM || x >= Descent.WIDTH - Descent.RIM || z < Descent.RIM || z >= Descent.DEPTH - Descent.RIM
                || y < bottom + Descent.RIM || y >= top) {
            return false;
        }
        double px = x + 0.5;
        double py = y + 0.5;
        double pz = z + 0.5;
        double rough = Double.NaN;
        for (Room room : rooms) {
            if (y < room.floor || py > room.y + 1.2 * room.ry) {
                continue;
            }
            if (style.built()) {
                if (room.inBox(px, py, pz, 0)) {
                    return true;
                }
                continue;
            }
            double dx = (px - room.x) / room.rx;
            double dy = (py - room.y) / room.ry;
            double dz = (pz - room.z) / room.rz;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < 1.4) {
                if (d < 0.6) {
                    return true;
                }
                if (Double.isNaN(rough)) {
                    rough = roughness(px, py, pz);
                }
                if (d < 1 + 0.4 * rough) {
                    return true;
                }
            }
        }
        for (Tunnel t : tunnels) {
            if (t.near(px, py, pz, 0.8)) {
                double d = t.distance(px, py, pz);
                if (d < t.radius + 0.8) {
                    if (Double.isNaN(rough)) {
                        rough = roughness(px, py, pz);
                    }
                    // Never narrower than a player needs.
                    if (d < Math.max(1.9, t.radius + 0.8 * rough)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private double roughness(double x, double y, double z) {
        return style.built() ? 0 : Noise.at(seed, x / 5.0, y / 4.0, z / 5.0);
    }

    /** The rock where it isn't open: patches of a second kind, and thin seams of a third. Built layers have lined walls. */
    Mat rock(int x, int y, int z, Nearby near) {
        if (style.built()) {
            return lining(x, y, z, near);
        }
        double patch = Noise.at(seed + 1, x / 11.0, y / 6.0, z / 11.0);
        double seam = Noise.at(seed + 2, x / 9.0, y / 5.0, z / 9.0);
        return Math.abs(seam) < 0.035 ? style.accent() : patch > 0.27 ? style.patch() : style.ground();
    }

    private Mat lining(int x, int y, int z, Nearby near) {
        double px = x + 0.5;
        double py = y + 0.5;
        double pz = z + 0.5;
        for (Room room : near.rooms) {
            if (room.inBox(px, py, pz, LINING)) {
                boolean panel = y == room.floor + 3 && Math.floorMod(x + z, style.panelEvery()) == 0;
                return panel ? style.accent() : style.patch();
            }
        }
        for (Tunnel t : near.tunnels) {
            if (t.near(px, py, pz, LINING) && t.distance(px, py, pz) < t.radius + LINING) {
                return style.patch();
            }
        }
        return style.ground();
    }
}
