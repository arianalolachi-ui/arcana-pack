package dev.arcana.staves.client.mesh;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.staves.ArcanaStaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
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
 * <p>Materials: names starting with {@code glow} are drawn full-bright; names containing {@code crystal} also
 * spin slowly around the staff's axis and bob along it.
 *
 * <p>Cost: the mesh is read once per resource reload; each frame writes its vertices once per visible staff (staff
 * meshes are kept to a few thousand triangles, tools/blender/build_staves.py checks the budget).
 */
public final class MeshStaffRenderer implements NoDataSpecialModelRenderer {

    private static final Logger LOG = LoggerFactory.getLogger("arcana_staves/mesh");

    /** Box-model frame (blocks): the staff's butt, and its axis rising 45 degrees to the upper right. */
    private static final float BUTT_X = 2.2f / 16f, BUTT_Y = 2.2f / 16f, BUTT_Z = 0.5f;
    private static final Matrix4f PLACE = new Matrix4f()
            .translate(BUTT_X, BUTT_Y, BUTT_Z)
            .rotateZ((float) Math.toRadians(-45));

    /** Crystal centre height in mesh space; matches GEM_K in tools/generate_assets.py (11.2 * sqrt 2 / 16). */
    public static final float CRYSTAL_HEIGHT = 0.99f;

    private static final float SPIN_DEG_PER_SEC = 40f;
    private static final float BOB_BLOCKS = 0.012f;
    private static final float BOB_PERIOD_SEC = 2.6f;
    private static final int FULL_BRIGHT = 0xF000F0;

    private final ObjMesh mesh;
    private final RenderType renderType;
    /** Per triangle: true when it belongs to a spinning crystal. */
    private final boolean[] crystal;
    /** Spin pivot (mesh space x, z): centre of the crystal triangles' bounds. */
    private final float pivotX, pivotZ;

    private MeshStaffRenderer(ObjMesh mesh, Identifier texture) {
        this.mesh = mesh;
        this.crystal = mesh.crystal;
        this.renderType = RenderTypes.entityCutout(texture);
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int t = 0; t < mesh.triangles; t++) {
            if (!crystal[t]) {
                continue;
            }
            for (int c = 0; c < 3; c++) {
                int i = (t * 3 + c) * ObjMesh.STRIDE;
                minX = Math.min(minX, mesh.data[i]);
                maxX = Math.max(maxX, mesh.data[i]);
                minZ = Math.min(minZ, mesh.data[i + 2]);
                maxZ = Math.max(maxZ, mesh.data[i + 2]);
            }
        }
        this.pivotX = minX <= maxX ? (minX + maxX) / 2 : 0;
        this.pivotZ = minZ <= maxZ ? (minZ + maxZ) / 2 : 0;
    }

    public static void init() {
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, ArcanaStaves.id("mesh"), Unbaked.CODEC);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil,
                       int outlineColor) {
        double sec = Util.getMillis() / 1000.0;
        float spin = (float) Math.toRadians((sec * SPIN_DEG_PER_SEC) % 360.0);
        float bob = (float) (Math.sin(sec * 2 * Math.PI / BOB_PERIOD_SEC) * BOB_BLOCKS);
        float cos = (float) Math.cos(spin), sin = (float) Math.sin(spin);
        collector.submitCustomGeometry(poseStack, renderType, (pose, vc) -> {
            Matrix4f m = new Matrix4f(pose.pose()).mul(PLACE);
            Matrix3f n = new Matrix3f(pose.normal()).mul(new Matrix3f(PLACE).normal());
            Vector3f p = new Vector3f();
            Vector3f q = new Vector3f();
            float[] d = mesh.data;
            for (int t = 0; t < mesh.triangles; t++) {
                boolean spinning = crystal[t];
                int lightHere = mesh.glow[t] ? FULL_BRIGHT : light;
                int base = t * 3 * ObjMesh.STRIDE;
                // Triangles go out as quads with the last corner repeated (entity render types draw quads).
                for (int c = 0; c < 4; c++) {
                    int i = base + Math.min(c, 2) * ObjMesh.STRIDE;
                    float x = d[i], y = d[i + 1], z = d[i + 2];
                    float nx = d[i + 5], ny = d[i + 6], nz = d[i + 7];
                    if (spinning) {
                        float rx = x - pivotX, rz = z - pivotZ;
                        x = pivotX + rx * cos - rz * sin;
                        z = pivotZ + rx * sin + rz * cos;
                        y += bob;
                        float tnx = nx * cos - nz * sin;
                        nz = nx * sin + nz * cos;
                        nx = tnx;
                    }
                    m.transformPosition(x, y, z, p);
                    n.transform(nx, ny, nz, q).normalize();
                    vc.addVertex(p.x, p.y, p.z, 0xFFFFFFFF, d[i + 3], d[i + 4], overlay, lightHere, q.x, q.y, q.z);
                }
            }
        });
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
    public record Unbaked(Identifier meshId, Identifier texture) implements SpecialModelRenderer.Unbaked<Void> {

        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("mesh").forGetter(Unbaked::meshId),
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture)
        ).apply(i, Unbaked::new));

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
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
