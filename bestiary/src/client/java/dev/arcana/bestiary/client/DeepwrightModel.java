package dev.arcana.bestiary.client;

import dev.arcana.bestiary.ArcanaBestiary;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/** One great eye in a brass housing with two shutters before it, ten jointed legs around, a tail of links behind. */
final class DeepwrightModel extends EntityModel<DeepwrightModel.State> {

    static final ModelLayerLocation LAYER = new ModelLayerLocation(ArcanaBestiary.id("deepwright"), "main");
    /** How much larger than its pixels it is drawn. */
    static final float SIZE = 2.0f;
    private static final int LEGS = 10;
    private static final int LINKS = 5;
    private static final float DOWN = (float) Math.PI / 180.0f;

    static final class State extends LivingEntityRenderState {
        boolean working;
        boolean shield;
        boolean raging;
        boolean dying;
        /** 0 shut, 1 open. */
        float eye;
    }

    private final ModelPart body;
    private final ModelPart upper;
    private final ModelPart lower;
    private final ModelPart[] legs = new ModelPart[LEGS];
    private final ModelPart[] shins = new ModelPart[LEGS];
    private final ModelPart[] tail = new ModelPart[LINKS];

    DeepwrightModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        upper = body.getChild("upper");
        lower = body.getChild("lower");
        for (int i = 0; i < LEGS; i++) {
            legs[i] = body.getChild("leg" + i);
            shins[i] = legs[i].getChild("shin");
        }
        ModelPart last = body;
        for (int i = 0; i < LINKS; i++) {
            tail[i] = last = last.getChild("tail");
        }
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", box(0, 0, -7, -7, -7, 14, 14, 14), PartPose.offset(0, 12.4f, 0));
        body.addOrReplaceChild("shell", box(56, 0, -9, -9, -2, 18, 16, 10), PartPose.offsetAndRotation(0, 0, 3, 0.12f, 0, 0));
        body.addOrReplaceChild("crown", box(80, 28, -4, -4, -4, 8, 4, 8), PartPose.offset(0, -7, -1));
        body.addOrReplaceChild("upper", box(0, 28, -8, 0, -4, 16, 8, 4), PartPose.offset(0, -8, -6.5f));
        body.addOrReplaceChild("lower", box(40, 28, -8, -8, -4, 16, 8, 4), PartPose.offset(0, 8, -6.5f));
        for (int i = 0; i < LEGS; i++) {
            float turn = azimuth(i);
            body.addOrReplaceChild("leg" + i, box(0, 40, -1.5f, 0, -1.5f, 3, 15, 3),
                            PartPose.offsetAndRotation(Mth.sin(turn) * 6.5f, 3, Mth.cos(turn) * 6.5f, 2.0f, turn, 0))
                    .addOrReplaceChild("shin", box(12, 40, -1, 0, -1, 2, 17, 2), PartPose.offsetAndRotation(0, 14, 0, -1.7f, 0, 0));
        }
        PartDefinition last = body;
        for (int i = 0; i < LINKS; i++) {
            float w = 6 - i;
            last = last.addOrReplaceChild("tail", box(28, 40, -w / 2, 0, -w / 2, w, 6, w),
                    i == 0 ? PartPose.offsetAndRotation(0, 5, 7, 0.7f, 0, 0) : PartPose.offsetAndRotation(0, 5.2f, 0, -0.18f, 0, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** Five on either side, none in front of the eye and none where the tail is. */
    private static float azimuth(int leg) {
        float side = leg % 2 == 0 ? 1.0f : -1.0f;
        return side * (0.55f + leg / 2 * 0.45f);
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    @Override
    public void setupAnim(State s) {
        super.setupAnim(s);
        float t = s.ageInTicks;
        body.y += Mth.sin(t * 0.07f) * 0.8f;
        body.xRot = s.working ? 0.45f : Math.clamp(s.xRot, -60.0f, 60.0f) * DOWN * 0.8f;
        body.zRot = Mth.sin(t * 0.05f) * 0.05f;
        if (s.raging || s.dying) {
            float wild = s.dying ? 0.14f : 0.05f;
            body.zRot += Mth.sin(t * 2.3f) * wild;
            body.x += Mth.sin(t * 3.1f) * wild * 6;
        }
        upper.visible = lower.visible = !s.raging;
        float open = s.eye * s.eye * (3.0f - 2.0f * s.eye);
        upper.xRot = -2.1f * open;
        lower.xRot = 2.1f * open;
        float pace = s.working ? 0.33f : s.raging || s.dying ? 0.5f : 0.12f;
        for (int i = 0; i < LEGS; i++) {
            float phase = i * 2.4f;
            // At work they all reach down in front of it; else they hang wide and feel their way. Shielded they draw in.
            legs[i].xRot = (s.working ? 1.15f : s.shield ? 2.45f : 2.0f) + Mth.sin(t * pace + phase) * (s.working ? 0.22f : 0.18f);
            shins[i].xRot = (s.working ? -1.0f : s.shield ? -2.1f : -1.7f) + Mth.cos(t * pace * 1.3f + phase) * (s.working ? 0.4f : 0.22f);
        }
        for (int i = 0; i < LINKS; i++) {
            tail[i].zRot = Mth.sin(t * 0.09f - i * 0.8f) * 0.16f;
            tail[i].xRot += Mth.cos(t * 0.07f - i * 0.7f) * 0.08f;
        }
    }
}
