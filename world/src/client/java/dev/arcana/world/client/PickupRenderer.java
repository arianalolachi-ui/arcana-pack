package dev.arcana.world.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.arcana.world.rest.Pickup;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;

/** A rest-room find: its item, larger than one on the ground, turning slowly and lit in the dark. */
final class PickupRenderer extends EntityRenderer<Pickup, ItemClusterRenderState> {

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float SCALE = 1.7F;
    private static final float TURN = 0.04F;

    private final ItemModelResolver models;
    private final RandomSource random = RandomSource.create();

    PickupRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getItemModelResolver();
        shadowRadius = 0.25F;
    }

    @Override
    public ItemClusterRenderState createRenderState() {
        return new ItemClusterRenderState();
    }

    @Override
    public void extractRenderState(Pickup entity, ItemClusterRenderState state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.extractItemGroupRenderState(entity, entity.stack(), models);
        state.lightCoords = FULL_BRIGHT;
    }

    @Override
    public void submit(ItemClusterRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        if (!state.item.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.06F * (float) Math.sin(state.ageInTicks * 0.08F), 0.0F);
            poseStack.scale(SCALE, SCALE, SCALE);
            poseStack.rotate(Axis.YP, state.ageInTicks * TURN);
            ItemEntityRenderer.submitMultipleFromCount(poseStack, collector, FULL_BRIGHT, state, random);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
