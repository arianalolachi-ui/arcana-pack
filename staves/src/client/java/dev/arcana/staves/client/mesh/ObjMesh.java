package dev.arcana.staves.client.mesh;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * A triangle mesh read from a Wavefront OBJ file (what Blender exports): positions, UVs and smooth normals per
 * corner, plus a "glow" flag per triangle for materials whose name starts with {@code glow} (crystals, drawn
 * full-bright). Polygons are split into triangle fans; anything else in the file (objects, groups, smoothing) is
 * ignored.
 *
 * <p>Stored flat for fast drawing: {@code data} holds 8 floats per corner (x, y, z, u, v, nx, ny, nz), three
 * corners per triangle, in the order {@link #glow} lists the triangles.
 */
public final class ObjMesh {

    public static final int STRIDE = 8;

    public final float[] data;
    public final boolean[] glow;
    /** Per triangle: material name contains {@code crystal} (animated by the renderer). */
    public final boolean[] crystal;
    /** Per triangle: see-through glass: every {@link #crystal}, and materials whose name contains {@code glass}. */
    public final boolean[] glass;
    /** Per triangle: metal that takes the crystal's colours: materials whose name contains {@code tint}. */
    public final boolean[] tint;
    /**
     * How far right (U) of a {@link #tint} material's own colours the texture holds the same metal without colour, to be
     * tinted. From the mesh file's "# tint_u" line, which tools/blender/build_staves.py writes; 0 without one.
     */
    public final float tintU;
    /**
     * Glowing flowers (FlowerGlow), four numbers each: the heart (x, y, z) and how far its light reaches. From the mesh
     * file's "# flower" lines, which tools/blender/build_staves.py writes; empty without any.
     */
    public final float[] flowers;
    /** Floating-ring kinds (see {@link #orbit}). */
    public static final byte NO_ORBIT = 0, ORBIT_LEFT = 1, ORBIT_RIGHT = 2, ORBIT_TUMBLE = 3;
    /**
     * Per triangle: which way it turns as a floating ring around the crystal (MeshStaffRenderer). Material names
     * containing {@code orbit} are floating rings: {@code orbit_tumble} turns top to bottom, {@code orbit_right} top
     * left to bottom right, and {@code orbit_left} (or any other) top right to bottom left.
     */
    public final byte[] orbit;
    /** Per triangle: material name starts with {@code tassel} (cloth the renderer swings, client/TasselPhysics). */
    public final boolean[] tassel;
    public final int triangles;
    public final float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
    public final float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    private ObjMesh(float[] data, boolean[] glow, boolean[] crystal, boolean[] glass, boolean[] tassel, byte[] orbit,
                    boolean[] tint, float tintU, float[] flowers) {
        this.flowers = flowers;
        this.tint = tint;
        this.tintU = tintU;
        this.orbit = orbit;
        this.data = data;
        this.glow = glow;
        this.crystal = crystal;
        this.glass = glass;
        this.tassel = tassel;
        this.triangles = glow.length;
        for (int i = 0; i < data.length; i += STRIDE) {
            for (int a = 0; a < 3; a++) {
                min[a] = Math.min(min[a], data[i + a]);
                max[a] = Math.max(max[a], data[i + a]);
            }
        }
    }

    public static ObjMesh read(BufferedReader in) throws IOException {
        List<float[]> v = new ArrayList<>();
        List<float[]> vt = new ArrayList<>();
        List<float[]> vn = new ArrayList<>();
        FloatList out = new FloatList();
        List<Boolean> glow = new ArrayList<>();
        List<Boolean> crystal = new ArrayList<>();
        List<Boolean> glass = new ArrayList<>();
        List<Boolean> tassel = new ArrayList<>();
        List<Byte> orbit = new ArrayList<>();
        List<Boolean> tint = new ArrayList<>();
        float tintU = 0;
        FloatList flowers = new FloatList();
        boolean tinted = false;
        byte orbiting = NO_ORBIT;
        boolean glowing = false;
        boolean crystalline = false;
        boolean seeThrough = false;
        boolean cloth = false;
        String line;
        int lineNo = 0;
        while ((line = in.readLine()) != null) {
            lineNo++;
            line = line.trim();
            if (line.startsWith("# tint_u ")) {
                tintU = Float.parseFloat(line.substring(9).trim());
            }
            if (line.startsWith("# flower ")) {
                flowers.add(floats(line.substring(2).split("\\s+"), 4));
            }
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case "v" -> v.add(floats(t, 3));
                case "vt" -> vt.add(floats(t, 2));
                case "vn" -> vn.add(floats(t, 3));
                case "usemtl" -> {
                    String name = t.length > 1 ? t[1].toLowerCase() : "";
                    glowing = name.startsWith("glow");
                    crystalline = name.contains("crystal");
                    seeThrough = crystalline || name.contains("glass");
                    cloth = name.startsWith("tassel");
                    orbiting = orbitKind(name);
                    tinted = name.contains("tint");
                }
                case "f" -> {
                    if (t.length < 4) {
                        throw new IOException("line " + lineNo + ": a face needs at least 3 corners");
                    }
                    int[][] corners = new int[t.length - 1][];
                    for (int i = 1; i < t.length; i++) {
                        corners[i - 1] = corner(t[i], v.size(), vt.size(), vn.size(), lineNo);
                    }
                    for (int i = 1; i + 1 < corners.length; i++) {
                        float[] faceNormal = faceNormal(v, corners[0], corners[i], corners[i + 1]);
                        for (int[] c : new int[][]{corners[0], corners[i], corners[i + 1]}) {
                            float[] p = v.get(c[0]);
                            float[] uv = c[1] >= 0 ? vt.get(c[1]) : new float[]{0, 0};
                            float[] n = c[2] >= 0 ? vn.get(c[2]) : faceNormal;
                            // OBJ's v runs up the image; Minecraft's runs down.
                            out.add(p[0], p[1], p[2], uv[0], 1.0f - uv[1], n[0], n[1], n[2]);
                        }
                        glow.add(glowing);
                        crystal.add(crystalline);
                        glass.add(seeThrough);
                        tassel.add(cloth);
                        orbit.add(orbiting);
                        tint.add(tinted);
                    }
                }
                default -> {
                }
            }
        }
        if (glow.isEmpty()) {
            throw new IOException("no faces");
        }
        boolean[] g = new boolean[glow.size()];
        boolean[] c = new boolean[glow.size()];
        boolean[] gl = new boolean[glow.size()];
        boolean[] ts = new boolean[glow.size()];
        byte[] o = new byte[glow.size()];
        boolean[] ti = new boolean[glow.size()];
        for (int i = 0; i < g.length; i++) {
            g[i] = glow.get(i);
            c[i] = crystal.get(i);
            gl[i] = glass.get(i);
            ts[i] = tassel.get(i);
            o[i] = orbit.get(i);
            ti[i] = tint.get(i);
        }
        return new ObjMesh(out.toArray(), g, c, gl, ts, o, ti, tintU, flowers.toArray());
    }

    static byte orbitKind(String material) {
        if (!material.contains("orbit")) {
            return NO_ORBIT;
        }
        return material.contains("orbit_tumble") ? ORBIT_TUMBLE
                : material.contains("orbit_right") ? ORBIT_RIGHT : ORBIT_LEFT;
    }

    private static float[] floats(String[] t, int n) {
        float[] f = new float[n];
        for (int i = 0; i < n && i + 1 < t.length; i++) {
            f[i] = Float.parseFloat(t[i + 1]);
        }
        return f;
    }

    /** "v", "v/vt", "v//vn" or "v/vt/vn", 1-based or negative (relative); returns 0-based indices, -1 if absent. */
    private static int[] corner(String s, int nv, int nvt, int nvn, int lineNo) throws IOException {
        String[] p = s.split("/", -1);
        int[] r = {index(p[0], nv), -1, -1};
        if (p.length > 1 && !p[1].isEmpty()) {
            r[1] = index(p[1], nvt);
        }
        if (p.length > 2 && !p[2].isEmpty()) {
            r[2] = index(p[2], nvn);
        }
        if (r[0] < 0 || r[0] >= nv || r[1] >= nvt || r[2] >= nvn) {
            throw new IOException("line " + lineNo + ": bad face corner " + s);
        }
        return r;
    }

    private static int index(String s, int count) {
        int i = Integer.parseInt(s);
        return i < 0 ? count + i : i - 1;
    }

    private static float[] faceNormal(List<float[]> v, int[] a, int[] b, int[] c) {
        float[] p = v.get(a[0]), q = v.get(b[0]), r = v.get(c[0]);
        float ux = q[0] - p[0], uy = q[1] - p[1], uz = q[2] - p[2];
        float wx = r[0] - p[0], wy = r[1] - p[1], wz = r[2] - p[2];
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        return len < 1.0e-9f ? new float[]{0, 1, 0} : new float[]{nx / len, ny / len, nz / len};
    }

    private static final class FloatList {
        private float[] a = new float[1024];
        private int n;

        void add(float... f) {
            if (n + f.length > a.length) {
                a = java.util.Arrays.copyOf(a, Math.max(a.length * 2, n + f.length));
            }
            System.arraycopy(f, 0, a, n, f.length);
            n += f.length;
        }

        float[] toArray() {
            return java.util.Arrays.copyOf(a, n);
        }
    }
}
