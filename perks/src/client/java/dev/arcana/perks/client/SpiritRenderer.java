package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.spirit.Companion;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** The spirits that perks give: a small see-through ghost that always faces the camera. */
final class SpiritRenderer extends EntityRenderer<Companion, EntityRenderState> {

    private static final float HALF = 0.27F;

    private final Identifier texture;

    /** @param name of the picture in textures/entity */
    SpiritRenderer(EntityRendererProvider.Context context, String name) {
        super(context);
        this.texture = ArcanaPerks.id("textures/entity/" + name + ".png");
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        Billboard.submit(poseStack, collector, camera, RenderTypes.entityTranslucent(texture), Companion.SIZE / 2, HALF);
        super.submit(state, poseStack, collector, camera);
    }
}
