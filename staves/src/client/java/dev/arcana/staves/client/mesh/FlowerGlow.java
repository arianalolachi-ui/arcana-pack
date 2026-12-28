package dev.arcana.staves.client.mesh;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The soft light round a staff's flowers (the Vaelen skin): a faint halo on each flower, and tiny motes that drift
 * straight out from its heart in every direction and fade away as they reach the edge of the halo.
 *
 * <p>Nothing is simulated or stored: where a mote is follows from the time alone, so motes move with the staff in any
 * view and cost no particles. It is only a look: the blocks around are not lit, which would be the costly part.
 *
 * <p>Bounded: {@link #MOTES} motes per flower, always; nothing beyond {@link #RANGE} blocks or in inventory icons
 * (MeshStaffRenderer).
 */
final class FlowerGlow {

    static final int MOTES = 8;
    static final float RANGE = 32f;

    /** Seconds from a flower's heart to the edge, on average; each mote has its own pace. */
    private static final double LIFE = 4.5;
    /** A mote's and the halo's colour: a warm white. */
    private static final int COLOUR = 0xFFF4D2;
    private static final float MOTE_SIZE = 0.0030f, MOTE_ALPHA = 0.95f;  // size: radius in blocks
    /** The halo is a wide faint disc with a smaller one on it, which together fade out smoothly. */
    private static final float[] HALO_SIZE = {1f, 0.5f}, HALO_ALPHA = {0.13f, 0.17f};
    private static final int HALO_SIDES = 12, MOTE_SIDES = 6;

    private FlowerGlow() {
    }

    /**
     * Writes the halos and motes as flat discs that face the camera, which is at the origin of the space {@code m}
     * leads to, in first person as well as in the world.
     *
     * @param flowers ObjMesh.flowers
     * @param whiteV  a V where the texture is white
     */
    static void draw(VertexConsumer vc, Matrix4f m, float[] flowers, double sec, float whiteV, int overlay, int light) {
        float scale = new Vector3f(m.m10(), m.m11(), m.m12()).length();
        Vector3f p = new Vector3f();
        for (int f = 0; f * 4 < flowers.length; f++) {
            float x = flowers[f * 4], y = flowers[f * 4 + 1], z = flowers[f * 4 + 2], reach = flowers[f * 4 + 3];
            for (int h = 0; h < HALO_SIZE.length; h++) {
                m.transformPosition(x, y, z, p);
                disc(vc, p, reach * HALO_SIZE[h] * scale, HALO_SIDES, HALO_ALPHA[h], whiteV, overlay, light);
            }
            for (int i = 0; i < MOTES; i++) {
                float alpha = mote(f * MOTES + i, sec, p);
                p.mul(reach).add(x, y, z);
                m.transformPosition(p);
                disc(vc, p, MOTE_SIZE * scale, MOTE_SIDES, alpha * MOTE_ALPHA, whiteV, overlay, light);
            }
        }
    }

    /**
     * One mote at one moment: its place in a sphere of radius 1 goes into {@code out}, and its opacity (0..1) is
     * returned. It leaves the centre, slows down on its way out and is gone at the edge, then sets out again another way.
     */
    static float mote(int id, double sec, Vector3f out) {
        double trip = sec / LIFE * (0.75 + 0.5 * random(id, 0, 0)) + random(id, 0, 1);
        long round = (long) Math.floor(trip);
        float life = (float) (trip - round);
        float way = 1f - (float) Math.pow(1f - life, 1.6);
        float up = 2f * random(id, round, 2) - 1f;
        double around = 2 * Math.PI * random(id, round, 3);
        float flat = (float) Math.sqrt(1f - up * up);
        out.set(flat * (float) Math.cos(around), up, flat * (float) Math.sin(around)).mul(way);
        return Math.min(1f, life / 0.1f) * (1f - way * way);
    }

    /** A fixed random number (0..1) for a mote, one of its trips, and a use. */
    private static float random(int id, long round, int use) {
        long h = (id * 31L + use) * 0x9E3779B97F4A7C15L + round * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
        return (h >>> 40) / (float) (1 << 24);
    }

    /** A round spot of light facing the camera, bright in the middle and gone at the rim: a fan of triangles. */
    private static void disc(VertexConsumer vc, Vector3f c, float radius, int sides, float alpha, float whiteV,
                             int overlay, int light) {
        int middle = (int) (alpha * 255f) << 24 | COLOUR;
        if (middle >>> 24 == 0) {
            return;
        }
        Vector3f toCamera = new Vector3f(c).negate().normalize();
        Vector3f right = Math.abs(toCamera.y) < 0.99f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        right.cross(toCamera).normalize();
        Vector3f up = new Vector3f(toCamera).cross(right);
        // Quads of the middle and three rim points: two triangles of the fan each.
        for (int s = 0; s < sides; s += 2) {
            for (int k = 0; k < 4; k++) {
                float x = 0, y = 0;
                if (k > 0) {
                    double a = 2 * Math.PI * (s + k - 1) / sides;
                    x = radius * (float) Math.cos(a);
                    y = radius * (float) Math.sin(a);
                }
                vc.addVertex(c.x + right.x * x + up.x * y, c.y + right.y * x + up.y * y, c.z + right.z * x + up.z * y,
                        k == 0 ? middle : COLOUR, 0.5f, whiteV, overlay, light, toCamera.x, toCamera.y, toCamera.z);
            }
        }
    }
}
