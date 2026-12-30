package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.spirit.Sprout;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** The walking mushroom: a flat picture that faces the camera, with a hop in its step. */
final class SproutRenderer extends EntityRenderer<Sprout, SproutRenderer.State> {

    private static final Identifier TEXTURE = ArcanaPerks.id("textures/entity/sprout.png");
    private static final float HALF = 0.5F;

    static final class State extends EntityRenderState {
        private float hop;
    }

    SproutRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.3F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Sprout sprout, State state, float partialTicks) {
        super.extractRenderState(sprout, state, partialTicks);
        double speed = Math.min(1.0, sprout.getDeltaMovement().horizontalDistance() * 12.0);
        state.hop = (float) (Math.abs(Math.sin((sprout.tickCount + partialTicks) * 0.45)) * 0.18 * speed);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Billboard.submit(poseStack, collector, camera, RenderTypes.entityCutout(TEXTURE), HALF + state.hop, HALF);
        super.submit(state, poseStack, collector, camera);
    }
}
