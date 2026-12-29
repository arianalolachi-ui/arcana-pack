package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.engine.Perk;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** A perk at an altar: its icon, turned to the camera, floating gently and lit in the dark. */
final class PerkPickupRenderer extends EntityRenderer<PerkPickup, PerkPickupRenderer.State> {

    private static final float HALF = 0.3F;
    private static final float BOB = 0.05F;
    private static final float BOB_SPEED = 0.1F;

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
            Billboard.submit(poseStack, collector, camera, RenderTypes.entityCutout(ArcanaPerksClient.texture(state.perk)),
                    state.lift, HALF);
        }
        super.submit(state, poseStack, collector, camera);
    }
}
