package dev.arcana.bestiary.client;

import net.minecraft.world.level.LightLayer;
import net.minecraft.core.BlockPos;
import dev.arcana.bestiary.engine.Burrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws the enemies: a model, its texture, and a second texture of the parts that glow in the dark (eyes, embers), so
 * you can tell what is out there before it is close.
 */
public final class EnemyRenderers {

    private EnemyRenderers() {
    }

    public static void init() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BestiaryEntities.GOLD, GoldRenderer::new);
        for (EnemyType kind : EnemyType.values()) {
            ModelLayerRegistry.registerModelLayer(EnemyModel.layer(kind), () -> switch (shape(kind)) {
                case SPIDER -> SpiderModel.createSpiderBodyLayer();
                case HUMAN -> EnemyModel.create(kind);
                case CRITTER -> CritterModel.create(kind);
            });
            EntityRenderers.<ArcanaEnemy>register(BuiltInClientRegistries.ENTITY_RENDERER, BestiaryEntities.of(kind),
                    context -> switch (shape(kind)) {
                        case SPIDER -> new Renderer<>(context, kind, new SpiderModel(context.bakeLayer(EnemyModel.layer(kind))));
                        case HUMAN -> new HumanRenderer(context, kind);
                        case CRITTER -> kind.bringsStaff() ? new WraithRenderer(context, kind)
                                : new Renderer<>(context, kind, new CritterModel(context.bakeLayer(EnemyModel.layer(kind))));
                    });
        }
    }

    private enum Shape {
        HUMAN, SPIDER, CRITTER
    }

    private static Shape shape(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER, SAPPER, SCATTERGUNNER, CINDER_ADEPT, SQUIB,
                 LONGSHOT, RATTLER, LOBBER, STORM_ADEPT, CRAGBACK, PYREBEARER,
                 WARCALLER, MENDER, TORCHFRAME, FROST_ADEPT,
                 HEXER, STOKER, BREWER, KEEPER, WROTH_KEEPER -> Shape.HUMAN;
            case SKITTERLING -> Shape.SPIDER;
            case BLIGHT_BLOAT, CAUSTIC_BLOAT, GNAWER, DUSKWING, CINDERFLY,
                 BROOD_BLOAT, SCORCHSKULL, GLOAMWING, KILNWASP, RIMESKULL,
                 MIREFLY, THORNBELL, GRAVEGNAW, TREADHULK, GRITWORM, DELVEWORM, WRIGHTLING,
                 GORGEWORM, COBBLING, STAFFWRAITH, FLEECELING, FLITTERFLEECE, BUZZFLEECE, PADDLER -> Shape.CRITTER;
        };
    }

    private static final class GoldRenderer extends ThrownItemRenderer<GoldNugget> {
        private GoldRenderer(EntityRendererProvider.Context context) {
            super(context, 0.9f, true);
        }

        @Override
        public boolean shouldRender(GoldNugget nugget, Frustum culler, double x, double y, double z, float partialTicks) {
            return nugget.shown() && super.shouldRender(nugget, culler, x, y, z, partialTicks);
        }
    }

    /** How big each is next to the model's own size (a player's, or a big spider's). */
    private static float size(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER, SCATTERGUNNER, LONGSHOT -> 0.95f;
            case SKITTERLING -> 0.42f;
            case SAPPER -> 0.8f;
            case WARCALLER, TORCHFRAME, HEXER -> 0.97f;
            case STOKER, BREWER -> 0.88f;
            case GRITWORM -> 0.5f;
            case DELVEWORM -> 1.25f;
            case GORGEWORM -> 2.2f;
            case COBBLING, STAFFWRAITH, FLEECELING, FLITTERFLEECE, BUZZFLEECE, PADDLER -> 1.0f;
            case MENDER -> 0.86f;
            case TREADHULK -> 1.25f;
            case CINDER_ADEPT, STORM_ADEPT, FROST_ADEPT -> 1.12f;
            case CRAGBACK -> 1.42f;
            case PYREBEARER -> 1.2f;
            case MIREFLY, GRAVEGNAW -> 1.3f;
            case THORNBELL -> 1.1f;
            case RATTLER, LOBBER -> 0.86f;
            case BLIGHT_BLOAT, GNAWER, DUSKWING, CINDERFLY -> 1.0f;
            case CAUSTIC_BLOAT -> 1.1f;
            case BROOD_BLOAT -> 2.1f;
            case SCORCHSKULL, RIMESKULL -> 1.15f;
            case GLOAMWING -> 1.9f;
            case KILNWASP -> 1.75f;
            case SQUIB -> 0.6f;
            case WRIGHTLING -> 1.2f;
            case KEEPER -> 1.1f;
            case WROTH_KEEPER -> 1.6f;
        };
    }

    private static class Renderer<M extends EntityModel<? super EnemyRenderState>>
            extends MobRenderer<ArcanaEnemy, EnemyRenderState, M> {
        private final EnemyType kind;
        private final Identifier texture;

        private Renderer(EntityRendererProvider.Context context, EnemyType kind, M model) {
            super(context, model, shape(kind) == Shape.HUMAN ? 0.45f * size(kind) : 0.35f);
            this.kind = kind;
            this.texture = texture(kind, "");
            addLayer(new Glow<>(this, RenderTypes.eyes(texture(kind, "_glow"))));
        }

        @Override
        public EnemyRenderState createRenderState() {
            return new EnemyRenderState();
        }

        @Override
        public void extractRenderState(ArcanaEnemy enemy, EnemyRenderState state, float partialTicks) {
            super.extractRenderState(enemy, state, partialTicks);
            state.kind = kind;
            state.roused = enemy.isAggressive();
            state.attack = enemy.attack();
            state.attackAge = enemy.attackAge(partialTicks);
            state.shields = enemy.shieldsUp();
            if (kind.burrow() != null) {
                Vec3 feet = enemy.getPosition(partialTicks);
                Vec3 middle = new Vec3(0.0, enemy.getBbHeight() / 2, 0.0);
                state.heading = enemy.getViewVector(partialTicks);
                state.parts = enemy.bodyBehind(feet.add(middle), state.heading.reverse());
                for (int i = 0; i < state.parts.length; i++) {
                    state.parts[i] = state.parts[i].subtract(feet);
                }
                state.size = size(kind);
                // The model turns every part by itself.
                state.bodyRot = 180.0f;
            }
        }

        @Override
        protected int getSkyLightLevel(ArcanaEnemy enemy, BlockPos at) {
            return brightest(enemy, super.getSkyLightLevel(enemy, at), LightLayer.SKY);
        }

        @Override
        protected int getBlockLightLevel(ArcanaEnemy enemy, BlockPos at) {
            return brightest(enemy, super.getBlockLightLevel(enemy, at), LightLayer.BLOCK);
        }

        /** It is black inside a block. A worm with its head in one is lit by whatever part of it still sticks out. */
        private int brightest(ArcanaEnemy enemy, int light, LightLayer layer) {
            if (kind.burrow() != null) {
                for (Vec3 part : enemy.bodyBehind(enemy.getBoundingBox().getCenter(), enemy.getLookAngle().reverse())) {
                    light = Math.max(light, enemy.level().getBrightness(layer, BlockPos.containing(part)));
                }
            }
            return light;
        }

        @Override
        public void submit(EnemyRenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
            super.submit(state, pose, nodes, camera);
            for (int i = 0; i < kind.shells().size() && !state.isInvisible; i++) {
                if ((state.shields & 1 << i) != 0) {
                    ShieldBall.submit(pose, nodes, state.boundingBoxHeight / 2, kind.shells().get(i).radius(), state.ageInTicks + i * 50,
                            1.0f, 0.42f, 0.85f, 0.45f);
                }
            }
        }

        /** A worm is longer than the head that counts as its body, and a shield wider. */
        @Override
        protected AABB getBoundingBoxForCulling(ArcanaEnemy enemy, float partialTicks) {
            AABB box = super.getBoundingBoxForCulling(enemy, partialTicks);
            if (kind.guards()) {
                return box.inflate(kind.shells().getFirst().radius());
            }
            return kind.burrow() == null ? box : box.inflate(Burrow.PARTS * kind.burrow().spacing());
        }

        @Override
        protected void scale(EnemyRenderState state, PoseStack pose) {
            float size = size(kind);
            pose.scale(size, size, size);
        }

        @Override
        protected float getFlipDegrees() {
            return shape(kind) == Shape.HUMAN ? 90.0f : 180.0f;
        }

        @Override
        public Identifier getTextureLocation(EnemyRenderState state) {
            return texture;
        }
    }

    /** One with hands, and what is in them. */
    private static final class HumanRenderer extends Renderer<EnemyModel> {
        private HumanRenderer(EntityRendererProvider.Context context, EnemyType kind) {
            super(context, kind, new EnemyModel(context.bakeLayer(EnemyModel.layer(kind))));
            addLayer(new ItemInHandLayer<>(this));
        }

        @Override
        public void extractRenderState(ArcanaEnemy enemy, EnemyRenderState state, float partialTicks) {
            super.extractRenderState(enemy, state, partialTicks);
            ArmedEntityRenderState.extractArmedEntityRenderState(enemy, state, itemModelResolver, partialTicks);
        }
    }

    /** No hands: its staff hangs in the air beside it. */
    private static final class WraithRenderer extends Renderer<CritterModel> {
        private WraithRenderer(EntityRendererProvider.Context context, EnemyType kind) {
            super(context, kind, new CritterModel(context.bakeLayer(EnemyModel.layer(kind))));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EnemyRenderState state, float yRot, float xRot) {
                    pose.pushPose();
                    // The model's space has y down, one block to 16 of its units.
                    pose.translate(-0.45f, 0.9f + 0.05f * Mth.sin(state.ageInTicks * 0.12f + 1.0f), -0.35f);
                    pose.rotateDegrees(Axis.XP, state.attack == null ? 180.0f : 235.0f);
                    state.rightHandItemState.submit(pose, nodes, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                    pose.popPose();
                }
            });
        }

        @Override
        public void extractRenderState(ArcanaEnemy enemy, EnemyRenderState state, float partialTicks) {
            super.extractRenderState(enemy, state, partialTicks);
            ArmedEntityRenderState.extractArmedEntityRenderState(enemy, state, itemModelResolver, partialTicks);
        }
    }

    private static Identifier texture(EnemyType kind, String part) {
        return ArcanaBestiary.id("textures/entity/" + kind.id() + part + ".png");
    }

    private static final class Glow<M extends EntityModel<? super EnemyRenderState>>
            extends RenderLayer<EnemyRenderState, M> {
        private final RenderType type;

        private Glow(RenderLayerParent<EnemyRenderState, M> parent, RenderType type) {
            super(parent);
            this.type = type;
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector nodes, int light,
                           EnemyRenderState state, float yRot, float xRot) {
            if (state.deathTime <= 0.0f && !state.isInvisible) {
                nodes.order(1).submitModel(getParentModel(), state, pose, type, light,
                        OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
    }
}
