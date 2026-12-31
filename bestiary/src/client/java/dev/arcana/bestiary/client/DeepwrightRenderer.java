package dev.arcana.bestiary.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.BossRules;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** The Deepwright, its eye that shines in the dark, and its shield: a ball of light in facets. */
final class DeepwrightRenderer extends MobRenderer<Deepwright, DeepwrightModel.State, DeepwrightModel> {

    private static final Identifier TEXTURE = ArcanaBestiary.id("textures/entity/deepwright.png");
    private static final RenderType GLOW = RenderTypes.eyes(ArcanaBestiary.id("textures/entity/deepwright_glow.png"));
    /** Its legs reach further than the body that counts. */
    private static final double REACH = 4.0;

    static void init() {
        ModelLayerRegistry.registerModelLayer(DeepwrightModel.LAYER, DeepwrightModel::create);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BestiaryEntities.DEEPWRIGHT, DeepwrightRenderer::new);
    }

    DeepwrightRenderer(EntityRendererProvider.Context context) {
        super(context, new DeepwrightModel(context.bakeLayer(DeepwrightModel.LAYER)), 1.4f);
        addLayer(new Glow(this));
    }

    @Override
    public DeepwrightModel.State createRenderState() {
        return new DeepwrightModel.State();
    }

    @Override
    public void extractRenderState(Deepwright boss, DeepwrightModel.State state, float partialTicks) {
        super.extractRenderState(boss, state, partialTicks);
        state.working = !boss.isAwake();
        state.shield = boss.isShielded();
        state.raging = boss.isRaging();
        state.dying = boss.isDying();
        state.eye = boss.eye(partialTicks);
    }

    @Override
    protected void scale(DeepwrightModel.State state, PoseStack pose) {
        pose.scale(DeepwrightModel.SIZE, DeepwrightModel.SIZE, DeepwrightModel.SIZE);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Deepwright boss, float partialTicks) {
        return super.getBoundingBoxForCulling(boss, partialTicks).inflate(REACH);
    }

    @Override
    public Identifier getTextureLocation(DeepwrightModel.State state) {
        return TEXTURE;
    }

    @Override
    public void submit(DeepwrightModel.State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        super.submit(state, pose, nodes, camera);
        if (state.shield) {
            ShieldBall.submit(pose, nodes, state.boundingBoxHeight / 2, BossRules.SHIELD, state.ageInTicks, 0.45f, 0.75f, 1.0f, 1.0f);
        }
    }

    private static final class Glow extends RenderLayer<DeepwrightModel.State, DeepwrightModel> {
        private Glow(RenderLayerParent<DeepwrightModel.State, DeepwrightModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, DeepwrightModel.State state, float yRot, float xRot) {
            nodes.order(1).submitModel(getParentModel(), state, pose, GLOW, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
