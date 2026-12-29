package dev.arcana.staves.client.mesh;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.engine.CrystalColour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import dev.arcana.staves.client.StaffSwing;
import dev.arcana.staves.client.TasselPhysics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Draws a staff from a Blender mesh (OBJ) with smooth per-vertex lighting, in place of the box model. Used through the
 * item definition: {@code {"type": "minecraft:special", "base": <box model for hold transforms>, "model":
 * {"type": "arcana_staves:mesh", "mesh": ..., "texture": ...}}}.
 *
 * <p>Mesh space (as modelled in Blender, exported Y-up): 1 unit = 1 block, the staff standing upright on the
 * origin, its crystal {@link #CRYSTAL_HEIGHT} up. {@link #PLACE} lays it along the item model's diagonal, where the box
 * models had it, so hold transforms and the crystal position (cast/StaffGeometry) still match.
 *
 * <p>Materials: names starting with {@code glow} are drawn full-bright; names containing {@code crystal} are
 * see-through glass with a light band sweeping over them, and spin slowly around the staff's axis and bob along it.
 * Their colour comes from the spells in the staff's row (CrystalRamps), or from the texture when that has none.
 * Names containing {@code glass} are the same see-through glass in the texture's own colour, without the spin (the
 * small crystals on the celestial staff's outer ring, which turn with it). Names containing {@code tint} are metal that
 * follows the crystal's colours in calmer shades (its second ring), or keeps the texture's when the row has none.
 * Flowers the mesh lists (ObjMesh.flowers) get a soft halo and drifting motes (FlowerGlow).
 *
 * <p>Cost: the mesh is read once per resource reload; each frame writes its vertices once per visible staff (staff
 * meshes are kept to a few thousand triangles, tools/blender/build_staves.py checks the budget).
 */
public final class MeshStaffRenderer implements SpecialModelRenderer<MeshStaffRenderer.Look> {

    private static final Logger LOG = LoggerFactory.getLogger("arcana_staves/mesh");

    /** Box-model frame (blocks): the staff's butt, and its axis rising 45 degrees to the upper right. */
    private static final float BUTT_X = 2.2f / 16f, BUTT_Y = 2.2f / 16f, BUTT_Z = 0.5f;
    private static final Matrix4f PLACE = new Matrix4f()
            .translate(BUTT_X, BUTT_Y, BUTT_Z)
            .rotateZ((float) Math.toRadians(-45));

    /** Crystal centre height in mesh space; matches GEM_K in tools/generate_assets.py (11.2 * sqrt 2 / 16). */
    public static final float CRYSTAL_HEIGHT = 0.99f;

    private static final float SPIN_DEG_PER_SEC = 40f;
    /**
     * Floating rings ("orbit" materials, ObjMesh.orbit), by kind: the axis each turns about (mesh space: x right,
     * y up along the staff, z out of the front face, the side a right-handed player sees in first person) and its
     * speed as a share of the crystal's spin. With a positive speed the side of the ring facing the player moves,
     * LEFT: from top right to bottom left (about the front face's top-left to bottom-right diagonal); RIGHT: from
     * top left to bottom right (about the other diagonal); TUMBLE: from top to bottom (about the left-right axis).
     * All three turn about the crystal's centre. They also bob this much more than the crystal.
     */
    private static final float[][] RING_AXIS = {
            null,
            {0.70710677f, -0.70710677f, 0f},
            {0.70710677f, 0.70710677f, 0f},
            {1f, 0f, 0f},
    };
    private static final float[] RING_SPEED = {0f, 1.6f, 0.8f, 0.7f};
    private static final float ORBIT_BOB = 1.4f;
    private static final float BOB_BLOCKS = 0.012f;
    private static final float BOB_PERIOD_SEC = 2.6f;
    private static final int FULL_BRIGHT = 0xF000F0;

    /** Crystal glass: opacity, brightness between glints, glint speed (radians/s) and bands along the height. */
    private static final float GLASS_ALPHA = 0.5f;
    private static final float SHIMMER_BASE = 0.82f;
    private static final float SHIMMER_SPEED = 1.8f;
    private static final float SHIMMER_BANDS = 30f;

    /** Facet glints: a light up and to the left; the half-vector toward a viewer looking along -Z in view space. */
    private static final float HALF_X, HALF_Y, HALF_Z;
    static {
        Vector3f half = new Vector3f(-0.35f, 0.75f, 0.55f).normalize().add(0, 0, 1).normalize();
        HALF_X = half.x;
        HALF_Y = half.y;
        HALF_Z = half.z;
    }
    private static final float GLINT_POWER = 18f;     // higher: smaller, sharper flashes
    private static final float GLINT_STRENGTH = 0.95f;
    private static final float TWINKLE_SPEED = 2.3f;  // radians/s per facet, each facet with its own phase
    private static final float TWINKLE_POWER = 60f;   // brief twinkles
    private static final float TWINKLE_STRENGTH = 0.8f;
    private static final float FACET_TINT_MIN = 0.78f; // facets differ in brightness from this to 1
    private static final float GLINT_LIFT = 0.0015f;  // blocks
    /** V of the white bottom row of a staff texture (32 pixels high), see tools/blender/build_staves.py. */
    private static final float HIGHLIGHT_V = 1f - 0.5f / 32f;

    private final ObjMesh mesh;
    private final RenderType renderType;
    private final RenderType glassType;
    /** Writes the glow silhouette (a staff on the ground that you aim at, client/InteractHighlight). */
    private final RenderType outlineType;
    /** Soft light: always bright, blended, and never hides what is drawn after it. */
    private final RenderType lightType;
    private final boolean hasCrystal;
    /** Anything see-through to draw: crystals or other glass. */
    private final boolean hasGlass;
    private final boolean hasTint;
    /** Per triangle: true when it belongs to a spinning crystal. */
    private final boolean[] crystal;
    /** Spin pivot (mesh space x, z): centre of the crystal triangles' bounds. */
    private final float pivotX, pivotZ;
    /** Middle of the crystal's height (mesh space y); each mesh has its own. */
    private final float crystalY;
    /** Per crystal or tinted-metal corner: its place in a colour ramp, by height (0 = that part's bottom). */
    private final int[] rampIndex;
    /** Per glass triangle: the first triangle of its flat facet, so a facet cut into slices still shades as one. */
    private final int[] facet;
    /**
     * Tassels (material "tassel"): per corner, which tassel (0 = left, 1 = right, -1 = not a tassel), how far down it
     * is (0 at the top, 1 at the tip) and its offset from the hanging line; and each tassel's top point and length.
     */
    /** How far down a tassel (0 top, 1 tip) it is fully free to swing; above that it stiffens toward the knot. */
    private static final float TASSEL_FREE_DEPTH = 0.55f;
    private final int[] tasselOf;
    private final float[] tasselDepth, tasselDx, tasselDz;
    private final float[][] tasselTop = new float[2][3];
    private final float[] tasselLength = new float[2];
    private final boolean hasTassels;

    private MeshStaffRenderer(ObjMesh mesh, Identifier texture) {
        this.mesh = mesh;
        this.crystal = mesh.crystal;
        this.renderType = RenderTypes.entityCutout(texture);
        this.glassType = RenderTypes.entityTranslucent(texture);
        this.outlineType = RenderTypes.outline(texture);
        this.lightType = RenderTypes.eyes(texture);
        boolean any = false, anyGlass = false, anyTint = false;
        for (int t = 0; t < mesh.triangles; t++) {
            any |= mesh.crystal[t];
            anyGlass |= mesh.glass[t];
            anyTint |= mesh.tint[t];
        }
        this.hasCrystal = any;
        this.hasGlass = anyGlass;
        this.hasTint = anyTint;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int t = 0; t < mesh.triangles; t++) {
            if (!crystal[t]) {
                continue;
            }
            for (int c = 0; c < 3; c++) {
                int i = (t * 3 + c) * ObjMesh.STRIDE;
                minX = Math.min(minX, mesh.data[i]);
                maxX = Math.max(maxX, mesh.data[i]);
                minY = Math.min(minY, mesh.data[i + 1]);
                maxY = Math.max(maxY, mesh.data[i + 1]);
                minZ = Math.min(minZ, mesh.data[i + 2]);
                maxZ = Math.max(maxZ, mesh.data[i + 2]);
            }
        }
        this.pivotX = minX <= maxX ? (minX + maxX) / 2 : 0;
        this.pivotZ = minZ <= maxZ ? (minZ + maxZ) / 2 : 0;
        this.crystalY = minY <= maxY ? (minY + maxY) / 2 : CRYSTAL_HEIGHT;
        this.rampIndex = new int[mesh.triangles * 3];
        rampIndices(mesh, mesh.crystal, rampIndex);
        rampIndices(mesh, mesh.tint, rampIndex);
        this.facet = facets(mesh);

        int corners = mesh.triangles * 3;
        tasselOf = new int[corners];
        tasselDepth = new float[corners];
        tasselDx = new float[corners];
        tasselDz = new float[corners];
        java.util.Arrays.fill(tasselOf, -1);
        float[] topY = {-Float.MAX_VALUE, -Float.MAX_VALUE};
        float[] botY = {Float.MAX_VALUE, Float.MAX_VALUE};
        float[][] sum = new float[2][3];
        boolean any2 = false;
        for (int t = 0; t < mesh.triangles; t++) {
            if (!mesh.tassel[t]) {
                continue;
            }
            any2 = true;
            for (int c = 0; c < 3; c++) {
                int i = (t * 3 + c) * ObjMesh.STRIDE;
                int k = mesh.data[i] < 0 ? 0 : 1;
                tasselOf[t * 3 + c] = k;
                topY[k] = Math.max(topY[k], mesh.data[i + 1]);
                botY[k] = Math.min(botY[k], mesh.data[i + 1]);
                sum[k][0] += mesh.data[i];
                sum[k][1] += 1;
                sum[k][2] += mesh.data[i + 2];
            }
        }
        this.hasTassels = any2;
        for (int k = 0; k < 2; k++) {
            if (sum[k][1] > 0) {
                tasselTop[k][0] = sum[k][0] / sum[k][1];
                tasselTop[k][1] = topY[k];
                tasselTop[k][2] = sum[k][2] / sum[k][1];
                tasselLength[k] = Math.max(1.0e-3f, topY[k] - botY[k]);
            }
        }
        for (int c = 0; c < corners; c++) {
            int k = tasselOf[c];
            if (k < 0) {
                continue;
            }
            int i = c * ObjMesh.STRIDE;
            tasselDepth[c] = (tasselTop[k][1] - mesh.data[i + 1]) / tasselLength[k];
            tasselDx[c] = mesh.data[i] - tasselTop[k][0];
            tasselDz[c] = mesh.data[i + 2] - tasselTop[k][2];
        }
    }

    /** Fills in the ramp places of one part's corners, bottom to top. */
    private static void rampIndices(ObjMesh mesh, boolean[] part, int[] out) {
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int c = 0; c < mesh.triangles * 3; c++) {
            if (part[c / 3]) {
                lo = Math.min(lo, mesh.data[c * ObjMesh.STRIDE + 1]);
                hi = Math.max(hi, mesh.data[c * ObjMesh.STRIDE + 1]);
            }
        }
        for (int c = 0; c < out.length; c++) {
            if (part[c / 3] && hi > lo) {
                out[c] = Math.round((mesh.data[c * ObjMesh.STRIDE + 1] - lo) / (hi - lo) * (CrystalColour.RAMP - 1));
            }
        }
    }

    private static int[] facets(ObjMesh mesh) {
        int[] out = new int[mesh.triangles];
        for (int t = 0; t < out.length; t++) {
            out[t] = t;
            for (int o = 0; mesh.glass[t] && o < t; o++) {
                int i = t * 3 * ObjMesh.STRIDE + 5, j = o * 3 * ObjMesh.STRIDE + 5; // the first corners' normals
                if (mesh.glass[o] && mesh.crystal[o] == mesh.crystal[t] && mesh.data[i] * mesh.data[j] + mesh.data[i + 1] * mesh.data[j + 1]
                        + mesh.data[i + 2] * mesh.data[j + 2] > 0.9999f) {
                    out[t] = o;
                    break;
                }
            }
        }
        return out;
    }

    /**
     * What a frame needs to know about one staff: the colours of its crystal and of metal that follows the crystal
     * (CrystalRamps; null = the texture's own), and its tassels (null = none, or hanging straight). Minecraft redraws an inventory icon when this changes, which
     * is why a row's colours are always the same array.
     */
    public record Look(int[] ramp, int[] metal, float[][] chains) {
    }

    @Override
    public Look extractArgument(ItemStack stack) {
        int[] ramp = hasCrystal ? CrystalRamps.of(stack) : null;
        float[][] chains = tassels(stack);
        int[] metal = hasTint ? CrystalRamps.metalOf(stack) : null;
        return ramp == null && metal == null && chains == null ? null : new Look(ramp, metal, chains);
    }

    private float[][] tassels(ItemStack stack) {
        if (!hasTassels) {
            return null;
        }
        float[][] chains = TasselPhysics.pose(stack);
        if (chains == null) {
            return null;
        }
        // A third row says which space the staff is drawn in: 1 = the first-person hand (view space), 0 = world.
        return new float[][]{chains[0], chains[1], {TasselPhysics.inFirstPersonHand(stack) ? 1f : 0f}};
    }

    /** Above this scale a pose is a GUI one (items there are drawn in pixels); tassels hang straight there. */
    private static final float GUI_SCALE = 4f;

    /**
     * Turns the world-axis chains into the staff's own frame, using the matrix the staff is drawn with right now, so
     * the tassels hang and swing correctly at whatever angle the staff is held (first person, third person, swings,
     * any future hold pose). Null when the pose isn't a world or hand one.
     */
    private static float[][] toModelFrame(float[][] arg, Matrix4f m) {
        if (arg == null) {
            return null;
        }
        Vector3f cx = new Vector3f(m.m00(), m.m01(), m.m02());
        Vector3f cy = new Vector3f(m.m10(), m.m11(), m.m12());
        Vector3f cz = new Vector3f(m.m20(), m.m21(), m.m22());
        float scale = cy.length();
        if (scale < 1.0e-6f || scale > GUI_SCALE) {
            return null;
        }
        cx.normalize();
        cy.normalize();
        cz.normalize();
        // In the first-person hand the matrix is in view space; the camera rotation takes view axes to world axes.
        Quaternionf toView = arg[2][0] > 0.5f
                ? Minecraft.getInstance().gameRenderer.mainCamera().rotation().conjugate(new Quaternionf())
                : null;
        float[][] out = new float[2][];
        Vector3f w = new Vector3f();
        for (int k = 0; k < 2; k++) {
            float[] src = arg[k];
            float[] dst = new float[src.length];
            for (int i = 0; i < src.length; i += 3) {
                w.set(src[i], src[i + 1], src[i + 2]);
                if (toView != null) {
                    w.rotate(toView);
                }
                dst[i] = w.dot(cx);
                dst[i + 1] = w.dot(cy);
                dst[i + 2] = w.dot(cz);
            }
            out[k] = dst;
        }
        return out;
    }

    public static void init() {
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, ArcanaStaves.id("mesh"), Unbaked.CODEC);
    }

    @Override
    public void submit(Look look, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay,
                       boolean foil, int outlineColor) {
        double sec = Util.getMillis() / 1000.0;
        float spin = (float) Math.toRadians((sec * SPIN_DEG_PER_SEC) % 360.0);
        Matrix3f[] rings = ringTurns(sec);
        float bob = (float) (Math.sin(sec * 2 * Math.PI / BOB_PERIOD_SEC) * BOB_BLOCKS);
        float shimmerPhase = (float) ((sec * SHIMMER_SPEED) % (2 * Math.PI));
        int[] ramp = look == null ? null : look.ramp();
        int[] metal = look == null ? null : look.metal();
        float[][] local = toModelFrame(look == null ? null : look.chains(), poseStack.last().pose());
        collector.submitCustomGeometry(poseStack, renderType,
                (pose, vc) -> draw(pose, vc, SOLID, light, overlay, spin, rings, bob, shimmerPhase, sec, local, metal, 0));
        if (hasGlass) {
            // Glass: translucent passes for the crystals after the solid parts; then the white facet glints on top.
            collector.submitCustomGeometry(poseStack, glassType,
                    (pose, vc) -> draw(pose, vc, GLASS, light, overlay, spin, rings, bob, shimmerPhase, sec, null, ramp, 0));
            collector.submitCustomGeometry(poseStack, glassType,
                    (pose, vc) -> draw(pose, vc, GLINT, light, overlay, spin, rings, bob, shimmerPhase, sec, null, null, 0));
        }
        if (mesh.flowers.length > 0 && isNearby(poseStack.last().pose(), FlowerGlow.RANGE)) {
            collector.submitCustomGeometry(poseStack, lightType, (pose, vc) -> FlowerGlow.draw(vc,
                    new Matrix4f(pose.pose()).mul(PLACE), mesh.flowers, sec, HIGHLIGHT_V, overlay, FULL_BRIGHT));
        }
        if (isNearby(poseStack.last().pose(), Float.MAX_VALUE)) {
            StaffSwing.submitStroke(poseStack.last().pose(),
                    PLACE.transformPosition(new Vector3f(pivotX, crystalY + bob, pivotZ)), collector);
        }
        if (outlineColor != 0) {
            // Glowing: Minecraft draws the outline around whatever is written in this pass, in its colour.
            collector.submitCustomGeometry(poseStack, outlineType, (pose, vc) -> draw(pose, vc, SILHOUETTE, light, overlay,
                    spin, rings, bob, shimmerPhase, sec, local, null, outlineColor));
        }
    }

    /** Whether the staff is in a hand or in the world, this near the camera (the origin), and not in an icon. */
    private static boolean isNearby(Matrix4f m, float range) {
        float scale = new Vector3f(m.m10(), m.m11(), m.m12()).length();
        return scale <= GUI_SCALE && new Vector3f(m.m30(), m.m31(), m.m32()).length() <= range;
    }

    private static final int SOLID = 0, GLASS = 1, GLINT = 2, SILHOUETTE = 3;

    /**
     * Each ring kind's turn at this moment. The angle is taken modulo a full turn only after the speed is applied,
     * so it never jumps (wrapping the crystal's angle first and then scaling it made the rings jerk once per turn).
     */
    private static Matrix3f[] ringTurns(double sec) {
        Matrix3f[] out = new Matrix3f[RING_AXIS.length];
        for (int k = 1; k < RING_AXIS.length; k++) {
            float a = (float) Math.toRadians((sec * SPIN_DEG_PER_SEC * RING_SPEED[k]) % 360.0);
            float[] ax = RING_AXIS[k];
            out[k] = new Matrix3f().rotation(a, ax[0], ax[1], ax[2]);
        }
        return out;
    }

    /**
     * Writes one pass: the solid triangles; the glass triangles as tinted glass with the shimmer band; or the
     * glass triangles again as white glints, bright on the facets that mirror the light toward the viewer and on
     * the occasional twinkling facet, skipped where there is no glint. The silhouette pass writes every triangle in
     * one flat colour, for the glow outline.
     */
    private void draw(PoseStack.Pose pose, VertexConsumer vc, int pass, int light, int overlay, float spin,
                      Matrix3f[] rings, float bob, float shimmerPhase, double sec, float[][] chains, int[] ramp,
                      int silhouetteColor) {
        boolean glass = pass == GLASS || pass == GLINT;
        Matrix4f m = new Matrix4f(pose.pose()).mul(PLACE);
        Matrix3f n = new Matrix3f(pose.normal()).mul(new Matrix3f(PLACE).normal());
        Vector3f p = new Vector3f();
        Vector3f q = new Vector3f();
        Vector3f r = new Vector3f();
        float cos = (float) Math.cos(spin), sin = (float) Math.sin(spin);
        float[] d = mesh.data;
        for (int t = 0; t < mesh.triangles; t++) {
            boolean spinning = crystal[t];
            if (pass != SILHOUETTE && mesh.glass[t] != glass) {
                continue;
            }
            Matrix3f ring = rings[mesh.orbit[t]];
            int lightHere = mesh.glow[t] ? FULL_BRIGHT : light;
            int base = t * 3 * ObjMesh.STRIDE;
            int glintAlpha = 0;
            float facetTint = 1f;
            if (glass) {
                int h = facet[t] * 0x9E3779B1;
                facetTint = FACET_TINT_MIN + (1 - FACET_TINT_MIN) * ((h >>> 8 & 0xFF) / 255f);
            }
            if (pass == GLINT) {
                // Facet normal (glass facets are flat-shaded), turned as the glass is, then into view space.
                float fnx = d[base + 5], fny = d[base + 6], fnz = d[base + 7];
                if (spinning) {
                    q.set(fnx * cos - fnz * sin, fny, fnx * sin + fnz * cos);
                } else {
                    q.set(fnx, fny, fnz);
                }
                if (ring != null) {
                    ring.transform(q);
                }
                n.transform(q).normalize();
                float spec = Math.max(0f, q.x * HALF_X + q.y * HALF_Y + q.z * HALF_Z);
                spec = (float) Math.pow(spec, GLINT_POWER);
                int h = facet[t] * 0x85EBCA6B;
                double phase = (h >>> 8 & 0xFFFF) / 65535.0 * 2 * Math.PI;
                float twinkle = (float) Math.pow(Math.max(0, Math.sin(sec * TWINKLE_SPEED + phase)), TWINKLE_POWER);
                float g = Math.min(1f, spec * GLINT_STRENGTH + twinkle * TWINKLE_STRENGTH);
                glintAlpha = (int) (255 * g);
                if (glintAlpha < 8) {
                    continue;
                }
            }
            // Triangles go out as quads with the last corner repeated (entity render types draw quads).
            for (int c = 0; c < 4; c++) {
                int i = base + Math.min(c, 2) * ObjMesh.STRIDE;
                float x = d[i], y = d[i + 1], z = d[i + 2];
                float nx = d[i + 5], ny = d[i + 6], nz = d[i + 7];
                int color = 0xFFFFFFFF;
                float u = d[i + 3], v = d[i + 4];
                if (pass == SILHOUETTE) {
                    color = silhouetteColor;
                } else if (pass == GLINT) {
                    color = glintAlpha << 24 | 0xFFFFFF;
                    v = HIGHLIGHT_V; // the texture's white bottom row
                } else if (glass) {
                    // Shimmer: a band of light running up and around the crystal (in its own, unspun frame,
                    // so the band travels across the facets as the crystal turns).
                    float around = (float) Math.atan2(z - pivotZ, x - pivotX);
                    float wave = (float) Math.sin(shimmerPhase + (y - CRYSTAL_HEIGHT) * SHIMMER_BANDS + around);
                    float glint = Math.max(0f, wave);
                    glint = glint * glint * glint; // narrow, bright band
                    float bright = facetTint * (SHIMMER_BASE + (1 - SHIMMER_BASE) * glint);
                    int alpha = (int) (255 * (GLASS_ALPHA + (1 - GLASS_ALPHA) * 0.6f * glint));
                    int tint = 0xFFFFFF;
                    if (ramp != null && spinning) {
                        tint = ramp[rampIndex[t * 3 + Math.min(c, 2)]];
                        v = HIGHLIGHT_V; // white in the texture, so only the row's colour shows
                    }
                    color = alpha << 24 | (int) ((tint >> 16 & 0xFF) * bright) << 16
                            | (int) ((tint >> 8 & 0xFF) * bright) << 8 | (int) ((tint & 0xFF) * bright);
                } else if (ramp != null && mesh.tint[t]) {
                    // Metal in the crystal's colours: the texture's colourless version of it, tinted.
                    color = 0xFF000000 | ramp[rampIndex[t * 3 + Math.min(c, 2)]];
                    u += mesh.tintU;
                }
                int corner = t * 3 + Math.min(c, 2);
                if (chains != null && tasselOf[corner] >= 0) {
                    // Bend the tassel along its simulated chain (tassel lengths, staff frame: x right, y up, z back).
                    int k = tasselOf[corner];
                    float[] ch = chains[k];
                    float f = Math.max(0f, Math.min(1f, tasselDepth[corner])) * (TasselPhysics.POINTS - 1);
                    int a = Math.min((int) f, TasselPhysics.POINTS - 2);
                    float w = f - a;
                    float len = tasselLength[k];
                    float bx = tasselTop[k][0] + (ch[a * 3] + (ch[a * 3 + 3] - ch[a * 3]) * w) * len + tasselDx[corner];
                    float by = tasselTop[k][1] + (ch[a * 3 + 1] + (ch[a * 3 + 4] - ch[a * 3 + 1]) * w) * len;
                    float bz = tasselTop[k][2] + (ch[a * 3 + 2] + (ch[a * 3 + 5] - ch[a * 3 + 2]) * w) * len
                            + tasselDz[corner];
                    // Firmly tied at the top: the upper part keeps its modelled shape and hands over to the
                    // simulated chain smoothly by TASSEL_FREE_DEPTH, so only the lower part swings freely.
                    float hang = Math.max(0f, Math.min(1f, tasselDepth[corner] / TASSEL_FREE_DEPTH));
                    float free = hang * hang * (3 - 2 * hang);
                    x += (bx - x) * free;
                    y += (by - y) * free;
                    z += (bz - z) * free;
                }
                if (spinning) {
                    float rx = x - pivotX, rz = z - pivotZ;
                    x = pivotX + rx * cos - rz * sin;
                    z = pivotZ + rx * sin + rz * cos;
                    y += bob;
                    float tnx = nx * cos - nz * sin;
                    nz = nx * sin + nz * cos;
                    nx = tnx;
                }
                if (pass == GLINT) {
                    // A hair outside the glass, so the glint never fights it for depth.
                    x += nx * GLINT_LIFT;
                    y += ny * GLINT_LIFT;
                    z += nz * GLINT_LIFT;
                }
                if (ring != null) {
                    // Floating rings: each kind turns its own way about the crystal's centre, and bobs a little
                    // more than the crystal.
                    ring.transform(x - pivotX, y - CRYSTAL_HEIGHT, z - pivotZ, r);
                    x = pivotX + r.x;
                    y = CRYSTAL_HEIGHT + r.y + bob * ORBIT_BOB;
                    z = pivotZ + r.z;
                    ring.transform(nx, ny, nz, r);
                    nx = r.x;
                    ny = r.y;
                    nz = r.z;
                }
                m.transformPosition(x, y, z, p);
                n.transform(nx, ny, nz, q).normalize();
                vc.addVertex(p.x, p.y, p.z, color, u, v, overlay, lightHere, q.x, q.y, q.z);
            }
        }
    }

    @Override
    public void getExtents(Consumer<org.joml.Vector3fc> out) {
        for (int c = 0; c < 8; c++) {
            Vector3f v = new Vector3f((c & 1) == 0 ? mesh.min[0] : mesh.max[0], (c & 2) == 0 ? mesh.min[1] : mesh.max[1],
                    (c & 4) == 0 ? mesh.min[2] : mesh.max[2]);
            out.accept(PLACE.transformPosition(v));
        }
    }

    /** JSON side: which mesh and texture. Baked on each resource reload. */
    public record Unbaked(Identifier meshId, Identifier texture) implements SpecialModelRenderer.Unbaked<Look> {

        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("mesh").forGetter(Unbaked::meshId),
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture)
        ).apply(i, Unbaked::new));

        @Override
        public SpecialModelRenderer<Look> bake(SpecialModelRenderer.BakingContext context) {
            // Mesh file: assets/<ns>/meshes/<path>.obj
            Identifier file = Identifier.fromNamespaceAndPath(meshId.getNamespace(), "meshes/" + meshId.getPath() + ".obj");
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
            if (res.isEmpty()) {
                LOG.error("Staff mesh not found: {}", file);
                return null;
            }
            try (BufferedReader in = res.get().openAsReader()) {
                ObjMesh mesh = ObjMesh.read(in);
                LOG.debug("Loaded staff mesh {} ({} triangles)", file, mesh.triangles);
                return new MeshStaffRenderer(mesh, texture);
            } catch (Exception e) {
                LOG.error("Could not read staff mesh {}", file, e);
                return null;
            }
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
