package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.engine.Perk;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** A perk at an altar: its icon, turned to the camera, floating gently and lit in the dark. */
final class PerkPickupRenderer extends EntityRenderer<PerkPickup, PerkPickupRenderer.State> {

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float HALF = 0.3F;
    private static final float BOB = 0.05F;
    private static final float BOB_SPEED = 0.1F;
    /** Corners as (x, y), counter-clockwise from the bottom left as the camera sees them. */
    private static final float[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    static final class State extends EntityRenderState {
        private Perk perk;
        private float lift;
    }

    PerkPickupRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.25F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PerkPickup entity, State state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.perk = entity.perk();
        // Neighbours bob out of step.
        state.lift = PerkPickup.SIZE / 2 + BOB * (float) Math.sin(state.ageInTicks * BOB_SPEED + entity.getId() * 2.1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.perk != null) {
            poseStack.pushPose();
            poseStack.translate(0.0F, state.lift, 0.0F);
            poseStack.rotate(camera.orientation);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(ArcanaPerksClient.texture(state.perk)),
                    PerkPickupRenderer::icon);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }

    private static void icon(PoseStack.Pose pose, VertexConsumer vertices) {
        Vector3f p = new Vector3f();
        for (float[] c : CORNERS) {
            pose.pose().transformPosition(c[0] * HALF, c[1] * HALF, 0.0F, p);
            // Normal straight up: the same light from every side, like particles.
            vertices.addVertex(p.x, p.y, p.z, 0xFFFFFFFF, (c[0] + 1) / 2, (1 - c[1]) / 2, OverlayTexture.NO_OVERLAY,
                    FULL_BRIGHT, 0.0F, 1.0F, 0.0F);
        }
    }
}
