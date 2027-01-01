package dev.arcana.bestiary.client;

import dev.arcana.bestiary.engine.Burrow;
import net.minecraft.world.phys.Vec3;
import dev.arcana.bestiary.engine.Attack;
import dev.arcana.bestiary.engine.EnemyType;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The enemies that don't stand on two legs: bloats, Gnawer, the bats, the burning insects and the skull. All boxes are our own; their
 * textures are laid out by tools/generate_bestiary_assets.py, which has the same ones.
 */
public final class CritterModel extends EntityModel<EnemyRenderState> {

    private static final float DOWN = (float) Math.PI / 180.0f;
    private static final int TENTACLES = 5;

    private final ModelPart body;
    /** Null for the bloats, who are all head. */
    private final ModelPart head;
    /** Whatever each has several of: tentacles, or legs. */
    private final List<ModelPart> limbs = new ArrayList<>();
    private final ModelPart rightWing;
    private final ModelPart leftWing;

    public CritterModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.hasChild("head") ? body.getChild("head") : null;
        for (int i = 0; body.hasChild("limb" + i); i++) {
            limbs.add(body.getChild("limb" + i));
        }
        rightWing = body.hasChild("right_wing") ? body.getChild("right_wing") : null;
        leftWing = body.hasChild("left_wing") ? body.getChild("left_wing") : null;
    }

    static LayerDefinition create(EnemyType kind) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        switch (kind) {
            case BLIGHT_BLOAT, CAUSTIC_BLOAT, BROOD_BLOAT -> {
                PartDefinition bell = root.addOrReplaceChild("body", box(0, 0, -5, -4, -5, 10, 8, 10)
                        .texOffs(0, 18).addBox(-6, 2, -6, 12, 2, 12), PartPose.offset(0, 12, 0));
                for (int i = 0; i < TENTACLES; i++) {
                    double turn = i * Math.PI * 2 / TENTACLES + 0.3;
                    bell.addOrReplaceChild("limb" + i, box(48, 0, -1, 0, -1, 2, 9, 2),
                            PartPose.offset((float) Math.cos(turn) * 3.4f, 3.5f, (float) Math.sin(turn) * 3.4f));
                }
            }
            case GNAWER -> {
                PartDefinition body = root.addOrReplaceChild("body", box(0, 0, -2.5f, -3, -4, 5, 5, 9), PartPose.offset(0, 20, 0));
                PartDefinition head = body.addOrReplaceChild("head", box(28, 0, -2, -2, -5, 4, 4, 5), PartPose.offset(0, -0.5f, -3.5f));
                CubeListBuilder ear = box(46, 0, -1, -2, 0, 2, 2, 1);
                head.addOrReplaceChild("right_ear", ear, PartPose.offsetAndRotation(-1.7f, -1.5f, -1.5f, 0, 0, -0.4f));
                head.addOrReplaceChild("left_ear", ear, PartPose.offsetAndRotation(1.7f, -1.5f, -1.5f, 0, 0, 0.4f));
                body.addOrReplaceChild("tail", box(0, 14, -0.5f, -0.5f, 0, 1, 1, 9), PartPose.offsetAndRotation(0, -1, 4.5f, -0.25f, 0, 0));
                for (int i = 0; i < 4; i++) {
                    body.addOrReplaceChild("limb" + i, box(46, 4, -1, 0, -1, 2, 3, 2),
                            PartPose.offset(i % 2 == 0 ? -1.8f : 1.8f, 1, i < 2 ? -2.5f : 3.5f));
                }
            }
            case DUSKWING, GLOAMWING -> {
                PartDefinition body = root.addOrReplaceChild("body", box(0, 0, -2, -1, -2, 4, 6, 4), PartPose.offset(0, 17, 0));
                PartDefinition head = body.addOrReplaceChild("head", box(16, 0, -2.5f, -4, -2.5f, 5, 4, 4), PartPose.offset(0, -0.5f, 0));
                CubeListBuilder ear = box(34, 0, -1, -3, -0.5f, 2, 3, 1);
                head.addOrReplaceChild("right_ear", ear, PartPose.offsetAndRotation(-1.8f, -3.5f, 0, 0, 0, -0.3f));
                head.addOrReplaceChild("left_ear", ear, PartPose.offsetAndRotation(1.8f, -3.5f, 0, 0, 0, 0.3f));
                body.addOrReplaceChild("right_wing", box(0, 12, -7, -1, 0, 7, 8, 0), PartPose.offset(-2, 0, 0.5f))
                        .addOrReplaceChild("tip", box(16, 12, -7, -1, 0, 7, 8, 0), PartPose.offset(-7, 0, 0));
                body.addOrReplaceChild("left_wing", mirrored(0, 12, 0, -1, 0, 7, 8, 0), PartPose.offset(2, 0, 0.5f))
                        .addOrReplaceChild("tip", mirrored(16, 12, 0, -1, 0, 7, 8, 0), PartPose.offset(7, 0, 0));
            }
            case CINDERFLY, KILNWASP, MIREFLY -> {
                PartDefinition body = root.addOrReplaceChild("body", box(24, 0, -2, -2, -2, 4, 4, 4), PartPose.offset(0, 18.5f, -1));
                body.addOrReplaceChild("head", box(40, 0, -2, -1.5f, -3, 4, 3, 3), PartPose.offset(0, 0, -2));
                body.addOrReplaceChild("abdomen", box(0, 0, -2.5f, -2, 0, 5, 5, 7), PartPose.offsetAndRotation(0, -0.5f, 1.5f, -0.35f, 0, 0));
                body.addOrReplaceChild("right_wing", box(0, 12, -9, 0, -2, 9, 0, 5), PartPose.offset(-1, -2, 0));
                body.addOrReplaceChild("left_wing", mirrored(0, 12, 0, 0, -2, 9, 0, 5), PartPose.offset(1, -2, 0));
                for (int i = 0; i < 6; i++) {
                    boolean right = i % 2 == 0;
                    body.addOrReplaceChild("limb" + i, box(56, 0, -0.5f, 0, -0.5f, 1, 3, 1),
                            PartPose.offsetAndRotation(right ? -1.5f : 1.5f, 1.8f, i / 2 * 1.3f - 1.3f, 0.3f, 0, right ? 0.4f : -0.4f));
                }
            }
            case WRIGHTLING -> {
                // A lantern with a lid, and four jointed arms that hang from it.
                PartDefinition lamp = root.addOrReplaceChild("body", box(0, 0, -3, -4, -3, 6, 7, 6)
                        .texOffs(0, 13).addBox(-4, -6, -4, 8, 2, 8).texOffs(32, 13).addBox(-1, -8, -1, 2, 2, 2), PartPose.offset(0, 16, 0));
                for (int i = 0; i < 4; i++) {
                    float turn = (i + 0.5f) * Mth.HALF_PI;
                    lamp.addOrReplaceChild("limb" + i, box(24, 0, -0.5f, 0, -0.5f, 1, 5, 1),
                                    PartPose.offsetAndRotation(Mth.sin(turn) * 3, 2, Mth.cos(turn) * 3, 0.7f, turn, 0))
                            .addOrReplaceChild("tip", box(28, 0, -0.5f, 0, -0.5f, 1, 5, 1), PartPose.offsetAndRotation(0, 5, 0, -1.2f, 0, 0));
                }
            }
            case SCORCHSKULL -> {
                PartDefinition skull = root.addOrReplaceChild("body", box(0, 0, -4, -5, -4, 8, 7, 8), PartPose.offset(0, 17, 0));
                skull.addOrReplaceChild("jaw", box(0, 15, -3, 0, -6, 6, 2, 6), PartPose.offset(0, 2, 2));
                // Two crossed sheets of flame on top, like a fire block.
                skull.addOrReplaceChild("flame0", box(32, 0, -5, -8, 0, 10, 8, 0), PartPose.offsetAndRotation(0, -4, 0, 0, 0.785f, 0));
                skull.addOrReplaceChild("flame1", box(32, 0, -5, -8, 0, 10, 8, 0), PartPose.offsetAndRotation(0, -4, 0, 0, -0.785f, 0));
            }
            case RIMESKULL -> {
                PartDefinition skull = root.addOrReplaceChild("body", box(0, 0, -4, -5, -4, 8, 7, 8), PartPose.offset(0, 17, 0));
                skull.addOrReplaceChild("jaw", box(0, 15, -3, 0, -6, 6, 2, 6), PartPose.offset(0, 2, 2));
                // A crown of icicles that leans outwards, and one beard of ice below.
                for (int i = 0; i < 6; i++) {
                    float turn = (float) (i * Math.PI / 3 + 0.5);
                    skull.addOrReplaceChild("limb" + i, box(32, 0, -1, i % 2 == 0 ? -7 : -5, -1, 2, i % 2 == 0 ? 7 : 5, 2),
                            PartPose.offsetAndRotation(Mth.sin(turn) * 3, -4, Mth.cos(turn) * 3, -0.35f * Mth.cos(turn), 0, 0.35f * Mth.sin(turn)));
                }
            }
            case COBBLING -> root.addOrReplaceChild("body", box(0, 0, -3, -3, -3, 6, 6, 6)
                    .texOffs(24, 0).addBox(-4, -2, -2, 1, 4, 4).texOffs(24, 0).addBox(3, -1, -2, 1, 4, 4)
                    .texOffs(0, 12).addBox(-2, -4, -2, 4, 1, 4), PartPose.offset(0, 20, 0));
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> {
                PartDefinition wool = root.addOrReplaceChild("body", box(0, 0, -4, -4, -5, 8, 7, 10), PartPose.offset(0, 15, 0));
                wool.addOrReplaceChild("head", box(36, 0, -2.5f, -3, -4, 5, 5, 5), PartPose.offset(0, -2, -5));
                for (int i = 0; i < 4; i++) {
                    wool.addOrReplaceChild("limb" + i, box(36, 10, -1, 0, -1, 2, 6, 2),
                            PartPose.offset(i % 2 == 0 ? -2.5f : 2.5f, 3, i < 2 ? -3 : 3));
                }
                if (kind != EnemyType.FLEECELING) {
                    int wide = kind == EnemyType.FLITTERFLEECE ? 10 : 7;
                    wool.addOrReplaceChild("right_wing", box(0, 18, -wide, 0, -3, wide, 0, 7), PartPose.offset(-3, -4, 0));
                    wool.addOrReplaceChild("left_wing", mirrored(0, 18, 0, 0, -3, wide, 0, 7), PartPose.offset(3, -4, 0));
                }
            }
            case PADDLER -> {
                PartDefinition duck = root.addOrReplaceChild("body", box(0, 0, -2.5f, -2, -4, 5, 4, 8), PartPose.offset(0, 19, 0));
                duck.addOrReplaceChild("head", box(28, 0, -1.5f, -5, -1.5f, 3, 6, 3).texOffs(28, 10).addBox(-1.5f, -3, -3.5f, 3, 1, 2),
                        PartPose.offset(0, -1, -3));
                duck.addOrReplaceChild("tail", box(40, 0, -1, -1, 0, 2, 1, 3), PartPose.offsetAndRotation(0, -1, 4, 0.5f, 0, 0));
                for (int i = 0; i < 2; i++) {
                    duck.addOrReplaceChild("limb" + i, box(40, 6, -0.5f, 0, -0.5f, 1, 3, 1).texOffs(40, 11).addBox(-1, 3, -2, 2, 0, 2),
                            PartPose.offset(i == 0 ? -1.2f : 1.2f, 2, 0));
                }
            }
            case STAFFWRAITH -> {
                // A hood with nothing in it but two lights, and a rag that hangs from it.
                PartDefinition hood = root.addOrReplaceChild("body", box(0, 0, -3, -3, -3, 6, 6, 6), PartPose.offset(0, 14, 0));
                for (int i = 0; i < 4; i++) {
                    float turn = i * Mth.HALF_PI;
                    hood.addOrReplaceChild("limb" + i, box(24, 0, -2.5f, 0, 0, 5, 7, 0),
                            PartPose.offsetAndRotation(Mth.sin(turn) * 2.5f, 3, Mth.cos(turn) * 2.5f, 0.15f, turn, 0));
                }
            }
            case THORNBELL -> {
                PartDefinition bulb = root.addOrReplaceChild("body", box(0, 0, -4, -8, -4, 8, 8, 8), PartPose.offset(0, 15, 0));
                for (int i = 0; i < 4; i++) {
                    bulb.addOrReplaceChild("limb" + i, box(0, 18, -4, -9, 0, 8, 9, 0),
                            PartPose.offsetAndRotation(Mth.sin(i * Mth.HALF_PI) * -4, -7, Mth.cos(i * Mth.HALF_PI) * -4, 0.5f, i * Mth.HALF_PI, 0));
                }
                root.addOrReplaceChild("stem", box(34, 0, -1.5f, 0, -1.5f, 3, 10, 3), PartPose.offset(0, 14, 0));
                for (int i = 0; i < 3; i++) {
                    root.addOrReplaceChild("leaf" + i, box(34, 14, -2, 0, -8, 4, 0, 8),
                            PartPose.offsetAndRotation(0, 23.5f, 0, -0.35f, i * 2.1f + 0.4f, 0));
                }
            }
            case GRAVEGNAW -> {
                PartDefinition skull = root.addOrReplaceChild("body", box(0, 0, -2.5f, -3, -6, 5, 5, 8), PartPose.offset(0, 18, 0));
                skull.addOrReplaceChild("jaw", box(0, 14, -2, 0, -6, 4, 1, 6), PartPose.offset(0, 2, 0.5f));
                PartDefinition last = skull;
                for (int i = 0; i < 5; i++) {
                    last = last.addOrReplaceChild("spine", box(28, 0, -1, -1, 0, 2, 2, 3), PartPose.offset(0, 0, i == 0 ? 2 : 3));
                    if (i > 0 && i < 4) {
                        last.addOrReplaceChild("rib", box(28, 6, -3, 0, 1, 6, 4, 0), PartPose.ZERO);
                    }
                }
            }
            case TREADHULK -> {
                PartDefinition hull = root.addOrReplaceChild("body", box(0, 0, -7, -3, -8, 14, 6, 16), PartPose.offset(0, 16, 0));
                hull.addOrReplaceChild("right_tread", box(0, 22, -11, 1, -10, 4, 7, 20), PartPose.ZERO);
                hull.addOrReplaceChild("left_tread", box(0, 22, 7, 1, -10, 4, 7, 20), PartPose.ZERO);
                hull.addOrReplaceChild("head", box(0, 49, -4, -5, -4, 8, 5, 8), PartPose.offset(0, -3, 0))
                        .addOrReplaceChild("barrel", box(32, 49, -1, -3.5f, -14, 2, 2, 10), PartPose.ZERO);
            }
            case GRITWORM, DELVEWORM, GORGEWORM -> {
                PartDefinition head = root.addOrReplaceChild("body", box(0, 0, -7, -7, -6, 14, 14, 12), PartPose.ZERO);
                CubeListBuilder jaw = box(52, 0, -1.5f, -3, -7, 3, 6, 2).texOffs(52, 10).addBox(-1, -2, -9, 2, 4, 2);
                for (int i = 0; i < 4; i++) {
                    head.addOrReplaceChild("limb" + i, jaw, PartPose.offsetAndRotation(Mth.cos(i * Mth.HALF_PI) * 5, Mth.sin(i * Mth.HALF_PI) * 5, 0,
                            0, 0, i * Mth.HALF_PI));
                }
                for (int i = 0; i < Burrow.PARTS - 1; i++) {
                    root.addOrReplaceChild("part" + i, box(0, 26, -6, -6, -7, 12, 12, 14), PartPose.ZERO);
                }
                root.addOrReplaceChild("part" + (Burrow.PARTS - 1), box(0, 52, -3, -3, -7, 6, 6, 6), PartPose.ZERO);
            }
            default -> throw new IllegalArgumentException(kind + " is not one of these");
        }
        return LayerDefinition.create(mesh, 64, kind == EnemyType.TREADHULK || kind.burrow() != null ? 64 : 32);
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    private static CubeListBuilder mirrored(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).mirror().addBox(x, y, z, w, h, d);
    }

    @Override
    public void setupAnim(EnemyRenderState s) {
        super.setupAnim(s);
        switch (s.kind) {
            case GNAWER -> run(s);
            case DUSKWING, GLOAMWING -> flutter(s);
            case CINDERFLY, KILNWASP, MIREFLY -> buzz(s);
            case THORNBELL -> bloom(s);
            case GRAVEGNAW -> writhe(s);
            case TREADHULK -> roll(s);
            case GRITWORM, DELVEWORM, GORGEWORM -> crawl(s);
            case COBBLING -> tumble(s);
            case STAFFWRAITH -> haunt(s);
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE, PADDLER -> graze(s);
            case SCORCHSKULL, RIMESKULL -> hover(s);
            case WRIGHTLING -> tinker(s);
            default -> drift(s);
        }
    }

    /** It breathes, its tentacles trail, and it squeezes itself flat to spit. */
    private void drift(EnemyRenderState s) {
        float squeeze = s.attack == null ? 0.0f : s.after() > 0.0f ? -0.25f * (1.0f - s.after()) : 0.28f * s.windup();
        float breath = Mth.sin(s.ageInTicks * 0.12f) * 0.05f + squeeze;
        body.yScale = 1.0f - breath;
        body.xScale = body.zScale = 1.0f + breath * 0.7f;
        body.xRot = 0.15f * s.walkAnimationSpeed;
        for (int i = 0; i < limbs.size(); i++) {
            ModelPart t = limbs.get(i);
            t.xRot = 0.35f * s.walkAnimationSpeed + Mth.sin(s.ageInTicks * 0.11f + i * 1.7f) * 0.22f;
            t.zRot = Mth.cos(s.ageInTicks * 0.09f + i * 2.3f) * 0.22f;
        }
    }

    private void run(EnemyRenderState s) {
        look(s);
        for (int i = 0; i < limbs.size(); i++) {
            float phase = i == 0 || i == 3 ? 0.0f : (float) Math.PI;
            limbs.get(i).xRot = Mth.cos(s.walkAnimationPos * 1.3f + phase) * 1.2f * s.walkAnimationSpeed;
        }
        body.getChild("tail").yRot = Mth.sin(s.ageInTicks * 0.2f + s.walkAnimationPos) * 0.35f;
        head.xRot += bite(s) * -0.7f;
        head.z -= bite(s) * 1.5f;
    }

    private void flutter(EnemyRenderState s) {
        look(s);
        boolean dash = s.attack != null && s.attack.kind() == Attack.Kind.LUNGE && s.after() > 0.0f;
        float beat = dash ? -0.9f : Mth.cos(s.ageInTicks * 1.1f) * 0.75f;
        rightWing.yRot = beat;
        leftWing.yRot = -beat;
        rightWing.getChild("tip").yRot = beat * 0.7f;
        leftWing.getChild("tip").yRot = -beat * 0.7f;
        body.xRot = dash ? 1.2f : 0.35f + 0.3f * bite(s);
        body.y += Mth.cos(s.ageInTicks * 1.1f) * 0.8f;
        head.xRot -= body.xRot;
    }

    private void buzz(EnemyRenderState s) {
        look(s);
        float beat = Mth.sin(s.ageInTicks * 2.6f) * 0.7f;
        rightWing.zRot = 0.25f + beat;
        leftWing.zRot = -0.25f - beat;
        body.getChild("abdomen").xRot = -0.35f - 0.7f * bite(s) + Mth.sin(s.ageInTicks * 0.2f) * 0.08f;
        body.y += Mth.sin(s.ageInTicks * 0.2f) * 0.6f;
    }

    /** The skull itself turns to you; the jaw drops before it bites, and the flames never stand still. */
    private void hover(EnemyRenderState s) {
        body.yRot = Math.clamp(s.yRot, -50.0f, 50.0f) * DOWN;
        body.xRot = Math.clamp(s.xRot, -40.0f, 40.0f) * DOWN - 0.25f * bite(s);
        body.zRot = Mth.sin(s.ageInTicks * 0.13f) * 0.08f;
        body.y += Mth.sin(s.ageInTicks * 0.17f) * 0.8f;
        body.getChild("jaw").xRot = 0.12f + 0.06f * Mth.sin(s.ageInTicks * 0.4f) + 0.7f * bite(s);
        for (int i = 0; i < 2 && s.kind == EnemyType.SCORCHSKULL; i++) {
            body.getChild("flame" + i).yScale = 1.0f + 0.22f * Mth.sin(s.ageInTicks * 0.9f + i * 2.0f);
        }
    }

    /** A stone rolling through the air. */
    private void tumble(EnemyRenderState s) {
        float faster = s.attack == null ? 0.0f : 0.5f * s.windup();
        body.xRot = s.ageInTicks * 0.13f + s.walkAnimationPos * 0.4f + faster;
        body.zRot = s.ageInTicks * 0.05f;
        body.y += Mth.sin(s.ageInTicks * 0.17f) * 0.8f;
    }

    /** Legs that walk, or hang down in the air, and wings if it has any. */
    private void graze(EnemyRenderState s) {
        look(s);
        for (int i = 0; i < limbs.size(); i++) {
            float phase = i == 0 || i == 3 ? 0.0f : (float) Math.PI;
            limbs.get(i).xRot = s.kind.flies() ? 0.35f + Mth.sin(s.ageInTicks * 0.15f + i) * 0.15f
                    : Mth.cos(s.walkAnimationPos * 1.3f + phase) * 1.1f * s.walkAnimationSpeed;
        }
        if (s.kind.flies()) {
            float beat = s.kind == EnemyType.BUZZFLEECE ? Mth.sin(s.ageInTicks * 2.6f) * 0.6f : Mth.cos(s.ageInTicks * 0.9f) * 0.7f;
            rightWing.zRot = 0.2f + beat;
            leftWing.zRot = -0.2f - beat;
        }
    }

    /** The hood looks your way and its rags never hang still. */
    private void haunt(EnemyRenderState s) {
        body.yRot = Math.clamp(s.yRot, -50.0f, 50.0f) * DOWN;
        body.xRot = Math.clamp(s.xRot, -40.0f, 40.0f) * DOWN;
        body.y += Mth.sin(s.ageInTicks * 0.12f) * 1.2f;
        for (int i = 0; i < limbs.size(); i++) {
            limbs.get(i).xRot = 0.2f + Mth.sin(s.ageInTicks * 0.15f + i * 1.9f) * 0.18f + 0.3f * s.walkAnimationSpeed;
        }
    }

    /** Its arms never rest, and all four reach forward for what it welds. */
    private void tinker(EnemyRenderState s) {
        body.yRot = Math.clamp(s.yRot, -50.0f, 50.0f) * DOWN;
        body.y += Mth.sin(s.ageInTicks * 0.2f) * 0.7f;
        body.zRot = Mth.sin(s.ageInTicks * 0.13f) * 0.1f;
        float work = s.attack == null ? 0.0f : 1.0f;
        for (int i = 0; i < limbs.size(); i++) {
            ModelPart arm = limbs.get(i);
            arm.xRot += Mth.sin(s.ageInTicks * (0.25f + work) + i * 1.9f) * 0.3f;
            arm.getChild("tip").xRot += Mth.cos(s.ageInTicks * (0.3f + work) + i * 2.3f) * 0.4f;
        }
        body.xRot = Math.clamp(s.xRot, -40.0f, 40.0f) * DOWN - 0.5f * work;
    }

    /** Its petals fold up before the seeds fly, and spring open with them. */
    private void bloom(EnemyRenderState s) {
        body.zRot = Mth.sin(s.ageInTicks * 0.05f) * 0.06f;
        body.xRot = Mth.cos(s.ageInTicks * 0.04f) * 0.06f;
        float open = s.attack == null ? 0.0f : s.after() > 0.0f ? 0.7f * (1.0f - s.after()) : -0.6f * s.windup();
        for (ModelPart petal : limbs) {
            petal.xRot += open + Mth.sin(s.ageInTicks * 0.07f) * 0.06f;
        }
        float swell = s.attack == null || s.after() > 0.0f ? 0.0f : 0.15f * s.windup();
        body.xScale = body.zScale = 1.0f + swell;
    }

    /** The skull looks at you and the spine snakes along behind. */
    private void writhe(EnemyRenderState s) {
        body.yRot = Math.clamp(s.yRot, -50.0f, 50.0f) * DOWN;
        body.xRot = Math.clamp(s.xRot, -40.0f, 40.0f) * DOWN - 0.25f * bite(s);
        body.y += Mth.sin(s.ageInTicks * 0.17f) * 0.8f;
        body.getChild("jaw").xRot = 0.1f + 0.75f * bite(s);
        ModelPart part = body;
        for (int i = 0; i < 5; i++) {
            part = part.getChild("spine");
            part.yRot = Mth.sin(s.ageInTicks * 0.25f - i * 0.8f) * 0.22f;
            part.xRot = Mth.cos(s.ageInTicks * 0.15f - i * 0.6f) * 0.12f;
        }
    }

    /** The hull shakes on its treads, the turret turns after you, and the barrel jumps back with every shot. */
    private void roll(EnemyRenderState s) {
        body.zRot = Mth.sin(s.walkAnimationPos * 1.6f) * 0.03f * s.walkAnimationSpeed;
        body.xRot = Mth.cos(s.walkAnimationPos * 1.1f) * 0.03f * s.walkAnimationSpeed;
        head.yRot = s.yRot * DOWN;
        head.xRot = Math.clamp(s.xRot, -30.0f, 20.0f) * DOWN;
        if (s.attack != null && s.attack.kind() == Attack.Kind.SHOOT) {
            head.getChild("barrel").z += 1.0f + Mth.sin(s.ageInTicks * 2.5f);
        }
    }

    /** Each part lies where the head has been and points to the one before it; the jaws never stop. */
    private void crawl(EnemyRenderState s) {
        if (s.parts.length == 0) {
            return;
        }
        Vec3 before = new Vec3(0.0, s.boundingBoxHeight / 2, 0.0);
        put(body, before, s.heading, s.size);
        for (ModelPart jaw : limbs) {
            jaw.yRot = 0.0f;
            jaw.xScale = jaw.yScale = 1.0f + 0.25f * Mth.sin(s.ageInTicks * 0.5f);
        }
        for (int i = 0; i < s.parts.length; i++) {
            ModelPart part = root().getChild("part" + i);
            put(part, s.parts[i], before.subtract(s.parts[i]).normalize(), s.size);
            float swell = 1.0f - 0.05f * i + 0.05f * Mth.sin(s.ageInTicks * 0.3f - i);
            part.xScale = part.yScale = swell;
            before = s.parts[i];
        }
    }

    /** From blocks in the world to the model's pixels, which run the other way in x and y. */
    private static void put(ModelPart part, Vec3 at, Vec3 way, float size) {
        part.setPos((float) (-at.x * 16 / size), (float) (24.016 - at.y * 16 / size), (float) (at.z * 16 / size));
        part.yRot = (float) Math.atan2(way.x, -way.z);
        part.xRot = (float) -Math.asin(Math.clamp(way.y, -1.0, 1.0));
        part.zRot = 0.0f;
    }

    private void look(EnemyRenderState s) {
        head.yRot = Math.clamp(s.yRot, -50.0f, 50.0f) * DOWN;
        head.xRot = Math.clamp(s.xRot, -40.0f, 40.0f) * DOWN;
    }

    /** 0 to 1 as it winds up an attack, and back to 0 after it. */
    private static float bite(EnemyRenderState s) {
        return s.attack == null ? 0.0f : s.windup() * (1.0f - s.after());
    }
}
