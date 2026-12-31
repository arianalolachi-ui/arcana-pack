package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.state.PerkManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * What families of perks make of a player's looks: a tail for rats, a hat for mushrooms, a halo for kind or cruel ones.
 * Perks belong to everyone in the run, so everyone looks the same, and what this client knows of its own player will do.
 */
final class Looks extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final Identifier HAT = ArcanaPerks.id("textures/entity/mushroom_hat.png");
    private static final Identifier TAIL = ArcanaPerks.id("textures/entity/rat_tail.png");
    private static final Identifier LIGHT = ArcanaPerks.id("textures/entity/halo_light.png");
    private static final Identifier DARK = ArcanaPerks.id("textures/entity/halo_dark.png");

    private static final int JOINTS = 8;
    private static final float JOINT = 2.5F;
    /** Model units (16 to a block) above the top of the head, and over a hat. */
    private static final float HALO_HEIGHT = 4.0F;
    private static final float OVER_HAT = 5.0F;
    private static final int LIGHT_SPARK = 0xFFE27A;
    private static final int DARK_SPARK = 0xC22A30;
    private static final int SPARK_TICKS = 5;
    private static final double SPARK_RING = 0.3;

    private final ModelPart hat = hat();
    private final ModelPart halo = halo();
    private final ModelPart tail = tail();

    private Looks(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    static void init() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (type == EntityTypes.PLAYER && renderer instanceof AvatarRenderer<?> players) {
                helper.register(new Looks(players));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(Looks::sparks);
    }

    /** Now and then a spark rises from a halo; not from your own while you look out through your eyes. */
    private static void sparks(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        int kind = AllyRules.halo(PerkManager.taken(mc.player));
        if (kind == 0) {
            return;
        }
        DustParticleOptions dust = new DustParticleOptions(kind > 0 ? LIGHT_SPARK : DARK_SPARK, 0.5F);
        for (Player player : mc.level.players()) {
            boolean unseen = player.isInvisible() || player.isSpectator()
                    || player == mc.player && mc.options.getCameraType().isFirstPerson();
            if (!unseen && player.getRandom().nextInt(SPARK_TICKS) == 0) {
                double turn = player.getRandom().nextDouble() * Math.PI * 2;
                mc.level.addParticle(dust, player.getX() + Math.cos(turn) * SPARK_RING, player.getY() + player.getBbHeight() + 0.3,
                        player.getZ() + Math.sin(turn) * SPARK_RING, 0.0, 0.05, 0.0);
            }
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state, float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.isInvisible || state.isSpectator) {
            return;
        }
        List<String> taken = PerkManager.taken(mc.player);
        boolean hatted = AllyRules.hasHat(taken);
        int kind = AllyRules.halo(taken);
        float time = state.ageInTicks;
        if (hatted) {
            draw(pose, nodes, getParentModel().head, hat, HAT, light, 0.0F, () -> { });
        }
        if (kind != 0) {
            float up = HALO_HEIGHT + (hatted ? OVER_HAT : 0.0F) + (float) Math.sin(time * 0.08) * 0.5F;
            draw(pose, nodes, getParentModel().head, halo, kind > 0 ? LIGHT : DARK, LightCoordsUtil.FULL_BRIGHT, up, () -> { });
        }
        if (AllyRules.hasTail(taken)) {
            float walk = Math.min(1.0F, state.walkAnimationSpeed);
            draw(pose, nodes, getParentModel().body, tail, TAIL, light, 0.0F, () -> swing(time, walk));
        }
    }

    /** The parts are shared by all players and drawn later, so each one is bent only when its turn comes. */
    private static void draw(PoseStack pose, SubmitNodeCollector nodes, ModelPart on, ModelPart part, Identifier texture, int light,
                             float up, Runnable bend) {
        pose.pushPose();
        on.translateAndRotate(pose);
        pose.translate(0.0F, -up / 16.0F, 0.0F);
        nodes.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, vertices) -> {
            bend.run();
            PoseStack own = new PoseStack();
            own.last().set(at);
            part.render(own, vertices, light, OverlayTexture.NO_OVERLAY);
        });
        pose.popPose();
    }

    /** Down and back from the hip, then curling up again; it swings, more while walking, each joint a little later. */
    private void swing(float time, float walk) {
        ModelPart joint = tail;
        for (int i = 0; i < JOINTS; i++) {
            joint = joint.getChild("joint");
            float wave = (float) Math.sin(time * 0.09F - i * 0.55F);
            joint.yRot = wave * (0.10F + 0.10F * walk);
            joint.xRot = i == 0 ? -0.75F + 0.35F * walk : 0.13F;
        }
    }

    private static ModelPart hat() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7.0F, -9.5F, -7.0F, 14.0F, 3.0F, 14.0F)
                .texOffs(0, 17).addBox(-5.5F, -11.5F, -5.5F, 11.0F, 2.0F, 11.0F)
                .texOffs(0, 30).addBox(-3.5F, -13.0F, -3.5F, 7.0F, 1.5F, 7.0F), PartPose.rotation(-0.06F, 0.0F, 0.05F));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    /** A ring with cut corners, lying flat. */
    private static ModelPart halo() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder ring = CubeListBuilder.create().texOffs(0, 0)
                .addBox(-3.0F, -8.0F, -5.0F, 6.0F, 1.0F, 1.0F).addBox(-3.0F, -8.0F, 4.0F, 6.0F, 1.0F, 1.0F)
                .addBox(-5.0F, -8.0F, -3.0F, 1.0F, 1.0F, 6.0F).addBox(4.0F, -8.0F, -3.0F, 1.0F, 1.0F, 6.0F);
        for (int corner = 0; corner < 4; corner++) {
            ring.addBox(corner % 2 == 0 ? -4.0F : 3.0F, -8.0F, corner / 2 == 0 ? -4.0F : 3.0F, 1.0F, 1.0F, 1.0F);
        }
        mesh.getRoot().addOrReplaceChild("ring", ring, PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    private static ModelPart tail() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition at = mesh.getRoot();
        for (int i = 0; i < JOINTS; i++) {
            float thick = 1.8F - 0.17F * i;
            at = at.addOrReplaceChild("joint", CubeListBuilder.create().texOffs(0, 0)
                            .addBox(-thick / 2, -thick / 2, 0.0F, thick, thick, JOINT + 0.2F),
                    i == 0 ? PartPose.offset(0.0F, 11.0F, 1.5F) : PartPose.offset(0.0F, 0.0F, JOINT));
        }
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }
}
