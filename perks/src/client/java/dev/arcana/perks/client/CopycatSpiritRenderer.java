package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.spirit.CopycatSpirit;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** The spirit of the Copycat Spirit perk: a small see-through ghost that always faces the camera. */
final class CopycatSpiritRenderer extends EntityRenderer<CopycatSpirit, EntityRenderState> {

    private static final Identifier TEXTURE = ArcanaPerks.id("textures/entity/copycat_spirit.png");
    private static final float HALF = 0.32F;

    CopycatSpiritRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        Billboard.submit(poseStack, collector, camera, RenderTypes.entityTranslucent(TEXTURE), CopycatSpirit.SIZE / 2, HALF);
        super.submit(state, poseStack, collector, camera);
    }
}
