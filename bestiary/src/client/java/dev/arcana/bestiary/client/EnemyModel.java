package dev.arcana.bestiary.client;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.Attack;
import dev.arcana.bestiary.engine.EnemyType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The enemies on two legs: Minecraft's humanoid body with a few parts of our own on it (a gun, a pack of bombs, a robe).
 * The textures are laid out by tools/generate_bestiary_assets.py, which has the same boxes.
 */
public final class EnemyModel extends HumanoidModel<EnemyRenderState> {

    private static final float DOWN = (float) Math.PI / 180.0f;

    /** The bomb in a Sapper's or Squib's hand. Null for the others. */
    private final ModelPart bomb;
    /** The Scattergunner's gun, away while it has a staff. Null for the others. */
    private final ModelPart[] gun;
    /** The Cinder Adept's robe, which hides the legs. Null for the others. */
    private final ModelPart robe;

    /** What circles a Storm Adept. None for the others. */
    private final ModelPart[] orbs;

    public EnemyModel(ModelPart root) {
        super(root);
        this.bomb = rightArm.hasChild("bomb") ? rightArm.getChild("bomb") : null;
        this.gun = rightArm.hasChild("barrel") ? new ModelPart[] {rightArm.getChild("barrel"), rightArm.getChild("stock")} : null;
        this.orbs = root.hasChild("orb0") ? new ModelPart[] {root.getChild("orb0"), root.getChild("orb1")} : new ModelPart[0];
        this.robe = root.hasChild("robe") ? root.getChild("robe") : null;
    }

    static ModelLayerLocation layer(EnemyType kind) {
        return new ModelLayerLocation(ArcanaBestiary.id(kind.id()), "main");
    }

    static LayerDefinition create(EnemyType kind) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0f);
        PartDefinition root = mesh.getRoot();
        switch (kind) {
            case SHAMBLER -> root.getChild("body").addOrReplaceChild("rags",
                    box(0, 32, -4.5f, 0.0f, -2.5f, 9, 6, 5), PartPose.offset(0.0f, 10.0f, 0.0f));
            case SAPPER -> {
                PartDefinition head = root.getChild("head");
                head.addOrReplaceChild("helmet", box(0, 32, -4.5f, -9.0f, -4.5f, 9, 4, 9), PartPose.ZERO);
                head.addOrReplaceChild("brim", box(0, 45, -5.0f, -5.5f, -6.0f, 10, 1, 11), PartPose.ZERO);
                root.getChild("body").addOrReplaceChild("pack", box(40, 32, -3.5f, 1.0f, 2.0f, 7, 8, 4), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(44, 48, -3.0f, 8.5f, -2.5f, 5, 5, 5), PartPose.ZERO);
            }
            case SCATTERGUNNER -> {
                PartDefinition head = root.getChild("head");
                head.addOrReplaceChild("brim", box(0, 32, -6.5f, -7.0f, -6.5f, 13, 1, 13), PartPose.ZERO);
                head.addOrReplaceChild("crown", box(0, 46, -4.5f, -11.0f, -4.5f, 9, 4, 9), PartPose.ZERO);
                PartDefinition arm = root.getChild("right_arm");
                // Along the arm: it points where the arm does.
                arm.addOrReplaceChild("barrel", box(54, 32, -2.0f, 7.0f, -3.0f, 2, 14, 3), PartPose.ZERO);
                arm.addOrReplaceChild("stock", box(38, 48, -2.5f, 3.0f, -2.0f, 3, 7, 4), PartPose.ZERO);
            }
            case CINDER_ADEPT -> {
                root.addOrReplaceChild("robe", box(0, 32, -5.0f, 0.0f, -3.5f, 10, 13, 7), PartPose.offset(0.0f, 10.5f, 0.0f));
                root.getChild("body").addOrReplaceChild("mantle", box(0, 53, -8.5f, -0.6f, -3.0f, 17, 4, 6), PartPose.ZERO);
                PartDefinition head = root.getChild("head");
                CubeListBuilder horn = box(36, 32, -1.0f, -6.0f, -1.0f, 2, 6, 2);
                head.addOrReplaceChild("right_horn", horn, PartPose.offsetAndRotation(-3.5f, -7.5f, 0.0f, -0.25f, 0.0f, -0.35f));
                head.addOrReplaceChild("left_horn", horn, PartPose.offsetAndRotation(3.5f, -7.5f, 0.0f, -0.25f, 0.0f, 0.35f));
            }
            case SQUIB -> {
                PartDefinition head = root.getChild("head");
                CubeListBuilder ear = box(0, 32, -6.0f, -1.5f, 0.0f, 6, 3, 1);
                head.addOrReplaceChild("right_ear", ear, PartPose.offsetAndRotation(-3.5f, -4.0f, 0.0f, 0.0f, 0.3f, 0.25f));
                head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(0, 32).mirror().addBox(0.0f, -1.5f, 0.0f, 6, 3, 1),
                        PartPose.offsetAndRotation(3.5f, -4.0f, 0.0f, 0.0f, -0.3f, -0.25f));
                head.addOrReplaceChild("nose", box(16, 32, -1.0f, -3.5f, -7.0f, 2, 2, 3), PartPose.ZERO);
                root.getChild("body").addOrReplaceChild("pouch", box(28, 32, -4.5f, 8.0f, -3.0f, 9, 4, 6), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(44, 48, -3.0f, 8.5f, -2.5f, 5, 5, 5), PartPose.ZERO);
            }
            case LONGSHOT -> {
                PartDefinition arm = root.getChild("right_arm");
                PartDefinition barrel = arm.addOrReplaceChild("barrel", box(56, 32, -1.5f, 5.0f, -2.5f, 2, 21, 2), PartPose.ZERO);
                barrel.addOrReplaceChild("scope", box(0, 32, -1.0f, 8.0f, -4.5f, 1, 5, 2), PartPose.ZERO);
                arm.addOrReplaceChild("stock", box(38, 50, -2.0f, 1.0f, -2.0f, 3, 8, 3), PartPose.ZERO);
                root.getChild("body").addOrReplaceChild("cape", box(8, 32, -5.0f, 0.0f, 0.0f, 10, 17, 1),
                        PartPose.offsetAndRotation(0.0f, 0.0f, 2.2f, 0.1f, 0.0f, 0.0f));
            }
            case RATTLER, LOBBER -> {
                CubeListBuilder tank = box(0, 32, -1.5f, 0.0f, 0.0f, 3, 9, 3);
                PartDefinition body = root.getChild("body");
                body.addOrReplaceChild("right_tank", tank, PartPose.offset(-2.0f, 0.5f, 2.0f));
                body.addOrReplaceChild("left_tank", tank, PartPose.offset(2.0f, 0.5f, 2.0f));
                root.getChild("head").addOrReplaceChild("helmet", box(0, 46, -4.5f, -9.0f, -4.5f, 9, 4, 9), PartPose.ZERO);
                PartDefinition arm = root.getChild("right_arm");
                if (kind == EnemyType.RATTLER) {
                    arm.addOrReplaceChild("barrel", box(54, 32, -2.0f, 8.0f, -3.0f, 2, 9, 3), PartPose.ZERO);
                    arm.addOrReplaceChild("stock", box(38, 48, -2.5f, 5.0f, -2.5f, 3, 6, 4), PartPose.ZERO)
                            .addOrReplaceChild("drum", box(40, 32, -2.0f, 8.0f, -7.0f, 2, 4, 4), PartPose.ZERO);
                } else {
                    root.getChild("head").addOrReplaceChild("snout", box(14, 32, -2.0f, -3.5f, -7.0f, 4, 3, 3), PartPose.ZERO);
                    arm.addOrReplaceChild("bomb", box(44, 48, -3.0f, 8.5f, -2.5f, 5, 5, 5), PartPose.ZERO);
                }
            }
            case STORM_ADEPT -> {
                root.addOrReplaceChild("robe", box(0, 32, -5.0f, 0.0f, -3.5f, 10, 13, 7), PartPose.offset(0.0f, 10.5f, 0.0f));
                root.getChild("body").addOrReplaceChild("mantle", box(0, 53, -8.5f, -0.6f, -3.0f, 17, 4, 6), PartPose.ZERO);
                CubeListBuilder spike = box(36, 32, -1.0f, -6.0f, -1.0f, 2, 6, 2);
                for (int i = 0; i < 3; i++) {
                    root.getChild("head").addOrReplaceChild("spike" + i, spike,
                            PartPose.offsetAndRotation(i * 3.0f - 3.0f, i == 1 ? -8.5f : -7.5f, -2.5f, 0.15f, 0.0f, (i - 1) * 0.35f));
                }
                for (int i = 0; i < 2; i++) {
                    root.addOrReplaceChild("orb" + i, box(46, 32, -1.5f, -1.5f, -1.5f, 3, 3, 3), PartPose.ZERO);
                }
            }
            case CRAGBACK -> {
                root.getChild("head").addOrReplaceChild("brow", box(0, 32, -4.5f, -6.5f, -5.5f, 9, 3, 3), PartPose.ZERO);
                CubeListBuilder slab = box(0, 40, -3.0f, -4.0f, -3.0f, 6, 5, 6);
                root.getChild("right_arm").addOrReplaceChild("slab", slab, PartPose.offsetAndRotation(-1.5f, 0.0f, 0.0f, 0.0f, 0.2f, -0.2f));
                root.getChild("left_arm").addOrReplaceChild("slab", slab, PartPose.offsetAndRotation(1.5f, 0.0f, 0.0f, 0.0f, -0.2f, 0.2f));
                root.getChild("body").addOrReplaceChild("ridge", box(26, 32, -4.0f, -1.0f, 1.8f, 8, 9, 3), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(26, 46, -5.0f, 8.0f, -4.0f, 8, 8, 8), PartPose.ZERO);
            }
            case PYREBEARER -> {
                root.getChild("body").addOrReplaceChild("hump", box(0, 32, -4.0f, -2.0f, 1.0f, 8, 7, 4), PartPose.ZERO);
                root.getChild("head").addOrReplaceChild("jaw", box(0, 44, -3.0f, 0.0f, -5.5f, 6, 2, 6),
                        PartPose.offsetAndRotation(0.0f, -1.0f, 0.5f, 0.2f, 0.0f, 0.0f));
                for (int i = 0; i < 2; i++) {
                    root.getChild("body").addOrReplaceChild("flame" + i, box(26, 32, -5.0f, -9.0f, 0.0f, 10, 9, 0),
                            PartPose.offsetAndRotation(0.0f, -1.5f, 3.0f, 0.0f, i == 0 ? 0.785f : -0.785f, 0.0f));
                }
            }
            case WARCALLER -> {
                CubeListBuilder tank = box(0, 32, -1.5f, 0.0f, 0.0f, 3, 9, 3);
                PartDefinition body = root.getChild("body");
                body.addOrReplaceChild("right_tank", tank, PartPose.offset(-2.0f, 0.5f, 2.0f));
                body.addOrReplaceChild("left_tank", tank, PartPose.offset(2.0f, 0.5f, 2.0f));
                body.addOrReplaceChild("cape", box(36, 32, -5.0f, 0.0f, 0.0f, 10, 14, 1),
                        PartPose.offsetAndRotation(0.0f, -0.2f, 5.2f, 0.12f, 0.0f, 0.0f));
                PartDefinition head = root.getChild("head");
                head.addOrReplaceChild("helmet", box(0, 46, -4.5f, -9.0f, -4.5f, 9, 4, 9), PartPose.ZERO);
                head.addOrReplaceChild("crest", box(14, 32, -0.5f, -13.0f, -4.5f, 1, 5, 9), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(44, 48, -3.0f, 8.5f, -2.5f, 5, 5, 5), PartPose.ZERO);
            }
            case MENDER -> {
                root.getChild("head").addOrReplaceChild("helmet", box(0, 46, -4.5f, -9.0f, -4.5f, 9, 4, 9), PartPose.ZERO);
                root.getChild("body").addOrReplaceChild("pack", box(14, 32, -4.0f, 0.5f, 2.0f, 8, 8, 3), PartPose.ZERO);
                PartDefinition arm = root.getChild("right_arm");
                arm.addOrReplaceChild("barrel", box(54, 32, -2.0f, 9.0f, -2.5f, 2, 6, 2), PartPose.ZERO);
                arm.addOrReplaceChild("stock", box(38, 48, -2.5f, 6.0f, -2.5f, 3, 5, 4), PartPose.ZERO);
            }
            case TORCHFRAME -> {
                root.getChild("body").addOrReplaceChild("drum", box(0, 32, -3.0f, 0.5f, 2.0f, 6, 8, 5), PartPose.ZERO);
                root.getChild("head").addOrReplaceChild("aerial", box(46, 32, 2.0f, -12.0f, 1.0f, 1, 4, 1), PartPose.ZERO);
                PartDefinition arm = root.getChild("right_arm");
                arm.addOrReplaceChild("barrel", box(54, 32, -2.0f, 10.0f, -1.5f, 2, 8, 3), PartPose.ZERO);
                arm.addOrReplaceChild("stock", box(24, 32, -3.5f, 5.0f, -2.5f, 5, 6, 5), PartPose.ZERO);
            }
            case FROST_ADEPT -> {
                root.addOrReplaceChild("robe", box(0, 32, -5.0f, 0.0f, -3.5f, 10, 13, 7), PartPose.offset(0.0f, 10.5f, 0.0f));
                PartDefinition mantle = root.getChild("body").addOrReplaceChild("mantle", box(0, 53, -8.5f, -0.6f, -3.0f, 17, 4, 6), PartPose.ZERO);
                CubeListBuilder spike = box(36, 32, -1.0f, -6.0f, -1.0f, 2, 6, 2);
                for (int i = 0; i < 5; i++) {
                    float turn = (i - 2) * 0.8f;
                    root.getChild("head").addOrReplaceChild("spike" + i, spike, PartPose.offsetAndRotation(Mth.sin(turn) * 3.5f, -7.0f,
                            Mth.cos(turn) * -3.5f, 0.3f * Mth.cos(turn), 0.0f, 0.3f * Mth.sin(turn)));
                }
                for (int i = 0; i < 4; i++) {
                    mantle.addOrReplaceChild("icicle" + i, spike, PartPose.offsetAndRotation(i < 2 ? -7.0f : 7.0f, 0.0f,
                            i % 2 == 0 ? -1.5f : 1.5f, 0.0f, 0.0f, i < 2 ? -0.5f : 0.5f));
                }
            }
            case HEXER -> {
                root.addOrReplaceChild("robe", box(0, 32, -5.0f, 0.0f, -3.5f, 10, 13, 7), PartPose.offset(0.0f, 10.5f, 0.0f));
                root.getChild("body").addOrReplaceChild("mantle", box(0, 53, -8.5f, -0.6f, -3.0f, 17, 4, 6), PartPose.ZERO);
                CubeListBuilder antler = box(36, 32, -1.0f, -7.0f, -1.0f, 2, 7, 2);
                CubeListBuilder tine = box(36, 42, -0.5f, -4.0f, -0.5f, 1, 4, 1);
                for (int side = -1; side <= 1; side += 2) {
                    PartDefinition horn = root.getChild("head").addOrReplaceChild("antler" + side, antler,
                            PartPose.offsetAndRotation(side * 2.8f, -7.5f, 0.0f, -0.2f, 0.0f, side * 0.55f));
                    horn.addOrReplaceChild("tine0", tine, PartPose.offsetAndRotation(0.0f, -3.0f, 0.0f, 0.0f, 0.0f, side * -1.0f));
                    horn.addOrReplaceChild("tine1", tine, PartPose.offsetAndRotation(0.0f, -6.5f, 0.0f, 0.5f, 0.0f, side * 0.7f));
                }
                root.getChild("left_arm").addOrReplaceChild("lantern", box(46, 32, -1.0f, 11.0f, -2.0f, 4, 5, 4), PartPose.ZERO);
            }
            case STOKER -> {
                root.getChild("head").addOrReplaceChild("hood", box(0, 46, -4.5f, -8.7f, -4.5f, 9, 5, 9), PartPose.ZERO);
                root.getChild("body").addOrReplaceChild("belt", box(0, 32, -4.5f, 8.0f, -2.5f, 9, 3, 5), PartPose.ZERO);
                PartDefinition pack = root.getChild("body").addOrReplaceChild("pack", box(28, 32, -3.0f, 1.0f, 2.0f, 6, 7, 3), PartPose.ZERO);
                pack.addOrReplaceChild("neck0", box(46, 32, -2.5f, -1.5f, 3.0f, 2, 3, 2), PartPose.ZERO);
                pack.addOrReplaceChild("neck1", box(46, 32, 0.5f, -1.0f, 3.0f, 2, 3, 2), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(44, 48, -2.5f, 8.5f, -1.5f, 3, 6, 3), PartPose.ZERO);
            }
            case BREWER -> {
                PartDefinition brim = root.getChild("head").addOrReplaceChild("brim", box(0, 32, -5.0f, -7.5f, -5.0f, 10, 1, 10), PartPose.ZERO);
                brim.addOrReplaceChild("hat", box(0, 45, -3.0f, -5.0f, -3.0f, 6, 5, 6), PartPose.offsetAndRotation(0.0f, -7.3f, 0.0f, -0.12f, 0.0f, 0.08f));
                root.getChild("body").addOrReplaceChild("pack", box(24, 45, -4.0f, 0.5f, 2.0f, 8, 8, 3), PartPose.ZERO);
                root.getChild("right_arm").addOrReplaceChild("bomb", box(48, 48, -3.0f, 8.5f, -2.0f, 4, 5, 4), PartPose.ZERO);
            }
            case KEEPER, WROTH_KEEPER -> {
                boolean wroth = kind == EnemyType.WROTH_KEEPER;
                root.addOrReplaceChild("robe", box(0, 32, -5.0f, 0.0f, -3.5f, 10, 13, 7), PartPose.offset(0.0f, 10.5f, 0.0f));
                root.getChild("body").addOrReplaceChild("mantle", box(0, 53, -8.5f, -0.6f, -3.0f, 17, 4, 6), PartPose.ZERO);
                PartDefinition head = root.getChild("head");
                head.addOrReplaceChild("mask", box(46, 32, -4.0f, -8.5f, -5.2f, 8, 11, 1), PartPose.ZERO);
                // Blades in a fan behind the head; the stronger one's go all the way round.
                int blades = wroth ? 12 : 7;
                CubeListBuilder blade = box(36, 32, -1.0f, -14.0f, 0.0f, 2, 8, 1);
                for (int i = 0; i < blades; i++) {
                    float turn = wroth ? i * Mth.TWO_PI / blades : (i - 3) * 0.45f;
                    head.addOrReplaceChild("blade" + i, blade, PartPose.offsetAndRotation(0.0f, -4.0f, 4.5f, 0.0f, 0.0f, turn));
                }
                if (wroth) {
                    for (int i = 0; i < 2; i++) {
                        root.addOrReplaceChild("orb" + i, box(36, 44, -1.5f, -1.5f, -1.5f, 3, 3, 3), PartPose.ZERO);
                    }
                }
            }
            default -> throw new IllegalArgumentException(kind + " does not stand on two legs");
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    @Override
    public void setupAnim(EnemyRenderState s) {
        super.setupAnim(s);
        if (s.hasStaff()) {
            wield(s);
        } else switch (s.kind) {
            case SHAMBLER -> shamble(s);
            case SAPPER, SQUIB, LOBBER, CRAGBACK, WARCALLER, STOKER, BREWER -> lob(s);
            case PYREBEARER -> {
                shamble(s);
                if (s.attack != null && s.attack.kind() == Attack.Kind.SHOOT) {
                    cast(s);
                }
            }
            case SCATTERGUNNER, LONGSHOT, RATTLER, MENDER, TORCHFRAME -> aim(s);
            case CINDER_ADEPT, STORM_ADEPT, FROST_ADEPT, HEXER -> cast(s);
            case KEEPER, WROTH_KEEPER -> {
                cast(s);
                rightLeg.visible = leftLeg.visible = false; // nothing under the robe: it floats
            }
            default -> {
            }
        }
        if (s.attack != null && s.attack.kind() == Attack.Kind.MELEE) {
            blow(s);
        }
        if (bomb != null) {
            bomb.visible = !s.hasStaff() && s.attack != null && s.attack.kind() == Attack.Kind.SHOOT && s.attackAge < s.attack.windupTicks();
        }
        if (gun != null) {
            for (ModelPart part : gun) {
                part.visible = !s.hasStaff();
            }
        }
        for (int i = 0; i < 2 && s.kind == EnemyType.PYREBEARER; i++) {
            body.getChild("flame" + i).yScale = 1.0f + 0.2f * Mth.sin(s.ageInTicks * 0.9f + i * 2.0f);
        }
        for (int i = 0; i < orbs.length; i++) {
            float turn = s.ageInTicks * 0.09f + i * Mth.PI;
            orbs[i].setPos(Mth.cos(turn) * 11.0f, 2.0f + Mth.sin(s.ageInTicks * 0.13f + i) * 2.0f, Mth.sin(turn) * 11.0f);
            orbs[i].yRot = -turn * 2.0f;
        }
        if (robe != null) {
            robe.xRot = 0.06f * s.walkAnimationSpeed + Mth.cos(s.walkAnimationPos * 0.6662f) * 0.12f * s.walkAnimationSpeed;
            if (s.kind.guards()) {
                robe.xRot = 0.15f + Mth.sin(s.ageInTicks * 0.08f) * 0.08f;
            }
        }
    }

    /** Hunched, one shoulder low, with the arms out once it is after someone; a lunge throws them forward. */
    private void shamble(EnemyRenderState s) {
        float hunch = s.attack != null && s.attack.kind() == Attack.Kind.LUNGE ? 0.35f + 0.35f * (s.windup() - s.after()) : 0.3f;
        lean(hunch);
        head.zRot = 0.18f;
        head.xRot += 0.1f;
        float sway = Mth.cos(s.ageInTicks * 0.09f) * 0.08f;
        if (s.roused) {
            boolean leaping = s.attack != null && s.attack.kind() == Attack.Kind.LUNGE;
            rightArm.xRot = (leaping ? -115.0f : -80.0f) * DOWN + sway;
            leftArm.xRot = (leaping ? -115.0f : -62.0f) * DOWN - sway;
            rightArm.yRot = -0.12f;
            leftArm.yRot = 0.2f;
        } else {
            rightArm.xRot = rightArm.xRot * 0.4f - 0.35f + sway;
            leftArm.xRot = leftArm.xRot * 0.4f - 0.2f - sway;
        }
    }

    /** A staff in the right hand: upright as it walks, levelled at you to cast, with a jolt each time it does. */
    private void wield(EnemyRenderState s) {
        boolean casting = s.attack != null && s.attack.kind() == Attack.Kind.SHOOT;
        float up = casting ? Mth.lerp(s.windup(), -40.0f, -85.0f) : s.roused ? -40.0f : -18.0f;
        rightArm.xRot = up * DOWN + (casting ? head.xRot + Mth.sin(s.after() * 18.0f) * 0.08f : 0.0f);
        rightArm.yRot = casting ? head.yRot : -0.1f;
        leftArm.xRot = leftArm.xRot * 0.5f - (s.roused ? 0.4f : 0.0f);
    }

    /** Bent under its pack. To throw, the right arm goes back over the shoulder and whips forward. */
    private void lob(EnemyRenderState s) {
        lean(s.kind == EnemyType.LOBBER || s.kind == EnemyType.WARCALLER ? 0.05f : 0.16f);
        if (s.attack != null && s.attack.kind() == Attack.Kind.SHOOT) {
            rightArm.xRot = s.after() > 0.0f ? Mth.lerp(ease(s.after()), -170.0f, -20.0f) * DOWN
                    : Mth.lerp(s.windup(), -60.0f, -200.0f) * DOWN;
            leftArm.xRot = -50.0f * DOWN;
        } else if (s.roused) {
            leftArm.xRot -= 0.3f;
        }
    }

    /** The gun rests low until it is after someone; then both hands bring it up, and it kicks when it fires. */
    private void aim(EnemyRenderState s) {
        if (s.roused) {
            float kick = s.attack != null && s.attack.kind() == Attack.Kind.SHOOT && s.after() > 0.0f
                    ? 0.5f * (1.0f - ease(s.after())) : 0.0f;
            boolean aiming = s.attack != null && s.attack.kind() == Attack.Kind.SHOOT;
            rightArm.yRot = -0.1f + head.yRot;
            rightArm.xRot = (aiming ? -90.0f : -62.0f) * DOWN + (aiming ? head.xRot : 0.0f) - kick;
            leftArm.yRot = 0.65f + head.yRot;
            leftArm.xRot = rightArm.xRot - 0.05f;
        } else {
            rightArm.xRot = -30.0f * DOWN + rightArm.xRot * 0.2f;
            rightArm.yRot = -0.35f;
            leftArm.xRot = -45.0f * DOWN + leftArm.xRot * 0.2f;
            leftArm.yRot = 0.7f;
        }
    }

    /** Hands folded into the sleeves until it casts: one arm rises with the fire in its palm. */
    private void cast(EnemyRenderState s) {
        if (s.attack != null && s.attack.kind() == Attack.Kind.SHOOT) {
            rightArm.xRot = s.after() > 0.0f ? Mth.lerp(ease(s.after()), -95.0f, -60.0f) * DOWN
                    : Mth.lerp(s.windup(), -60.0f, -150.0f) * DOWN;
            leftArm.xRot = -35.0f * DOWN;
            leftArm.zRot = -0.5f;
        } else if (s.roused) {
            float sway = Mth.cos(s.ageInTicks * 0.12f) * 0.1f;
            rightArm.xRot = -55.0f * DOWN + sway;
            leftArm.xRot = -55.0f * DOWN - sway;
            rightArm.zRot = 0.25f;
            leftArm.zRot = -0.25f;
        } else {
            rightArm.xRot = leftArm.xRot = -48.0f * DOWN;
            rightArm.yRot = -0.55f;
            leftArm.yRot = 0.55f;
        }
    }

    /** A blow: the right arm up, then down on you. */
    private void blow(EnemyRenderState s) {
        rightArm.yRot = 0.0f;
        rightArm.xRot = s.after() > 0.0f ? Mth.lerp(ease(s.after()), -140.0f, -20.0f) * DOWN
                : Mth.lerp(s.windup(), -50.0f, -140.0f) * DOWN;
    }

    /** Bends the back forward from the hips: the upper parts move ahead and the legs stay under the body. */
    private void lean(float angle) {
        body.xRot = angle;
        float back = Mth.sin(angle) * 12.0f;
        float drop = (1.0f - Mth.cos(angle)) * 12.0f;
        for (ModelPart part : new ModelPart[] {head, body, rightArm, leftArm}) {
            part.z -= back;
            part.y += drop;
        }
    }

    private static float ease(float t) {
        return 1.0f - (1.0f - t) * (1.0f - t);
    }
}
