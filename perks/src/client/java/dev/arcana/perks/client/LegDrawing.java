package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.state.Legs;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Draws the limbs of Many Legs and Long Legs. Each foot stays where it stands until the body has moved too far from it,
 * then takes a step; one of them darts at the enemy the server lets the legs strike. Only looks: nothing here decides.
 */
final class LegDrawing {

    private static final Identifier TEXTURE = ArcanaPerks.id("textures/entity/leg.png");
    private static final double HIP = 0.75;
    private static final double SPREAD = 1.25;
    private static final double STRIDE = 0.75;
    private static final double DROP = 2.2;
    private static final double KNEE = 0.55;
    private static final double STEP_SPEED = 0.45;
    private static final double THICK = 0.055;
    private static final double MOST_AWAY = 48.0;

    private static final class Leg {
        private Vec3 stands;
        private Vec3 foot;
        private Vec3 before;
    }

    private static final Map<Player, Leg[]> LEGS = new HashMap<>();

    private LegDrawing() {
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(LegDrawing::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(LegDrawing::draw);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            LEGS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        for (Iterator<Player> it = LEGS.keySet().iterator(); it.hasNext(); ) {
            Player p = it.next();
            if (p.isRemoved() || p.level() != mc.level || !shown(mc, p)) {
                it.remove();
            }
        }
        for (Player player : mc.level.players()) {
            if (shown(mc, player)) {
                walk(player, LEGS.compute(player, (p, legs) -> {
                    int wanted = AllyRules.legs(Legs.of(p));
                    return legs != null && legs.length == wanted ? legs : new Leg[wanted];
                }));
            }
        }
    }

    private static boolean shown(Minecraft mc, Player player) {
        return Legs.of(player) > 0 && player.isAlive() && !player.isSpectator() && !player.isInvisible()
                && player.distanceToSqr(mc.player) < MOST_AWAY * MOST_AWAY;
    }

    private static void walk(Player player, Leg[] legs) {
        Entity foe = player.tickCount % AllyRules.LEG_STRIKE_TICKS < 4 ? Legs.target(player) : null;
        for (int i = 0; i < legs.length; i++) {
            Vec3 wanted = stand(player, i, legs.length);
            if (legs[i] == null) {
                legs[i] = new Leg();
                legs[i].stands = legs[i].foot = legs[i].before = wanted;
            }
            Leg leg = legs[i];
            leg.before = leg.foot;
            if (leg.stands.distanceToSqr(wanted) > STRIDE * STRIDE) {
                leg.stands = wanted;
            }
            boolean strikes = foe != null && i == player.tickCount / AllyRules.LEG_STRIKE_TICKS % legs.length;
            leg.foot = leg.foot.lerp(strikes ? foe.getBoundingBox().getCenter() : leg.stands, strikes ? 0.8 : STEP_SPEED);
        }
    }

    /** Where this foot would like to be: out to its side, on a wall if there is one, else on the ground below. */
    private static Vec3 stand(Player player, int i, int count) {
        // Half of them left, half right, spread from front to back.
        int pair = i / 2;
        double along = count == 2 ? 0.0 : (double) pair / (count / 2 - 1) - 0.5;
        double turn = Math.toRadians(player.yBodyRot) + (i % 2 == 0 ? 1 : -1) * (Math.PI / 2 - along * 1.4) + Math.PI / 2;
        Vec3 out = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
        Vec3 hip = hip(player.position());
        Vec3 ahead = player.getDeltaMovement().multiply(4.0, 0.0, 4.0);
        Vec3 side = hit(player, hip, hip.add(out.scale(SPREAD)).add(ahead));
        return side != null ? side : or(hit(player, hip.add(out.scale(SPREAD)).add(ahead),
                hip.add(out.scale(SPREAD)).add(ahead).add(0.0, -DROP, 0.0)), hip.add(out.scale(SPREAD)).add(0.0, -0.9, 0.0));
    }

    private static Vec3 or(Vec3 a, Vec3 b) {
        return a != null ? a : b;
    }

    private static Vec3 hip(Vec3 feet) {
        return feet.add(0.0, HIP, 0.0);
    }

    private static Vec3 hit(Player player, Vec3 from, Vec3 to) {
        HitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    private static void draw(LevelSubmitContext context) {
        if (LEGS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        LEGS.forEach((player, legs) -> {
            float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(player));
            Vec3 hip = hip(player.getPosition(part)).subtract(camera);
            int light = LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(player.getEyePosition()));
            for (Leg leg : legs) {
                if (leg == null) {
                    continue;
                }
                Vec3 foot = leg.before.lerp(leg.foot, part).subtract(camera);
                Vec3 knee = hip.lerp(foot, 0.5).add(0.0, KNEE, 0.0);
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(TEXTURE),
                        (pose, vertices) -> {
                            limb(pose, vertices, hip, knee, light, THICK, THICK * 0.8);
                            limb(pose, vertices, knee, foot, light, THICK * 0.8, THICK * 0.35);
                        });
            }
        });
    }

    /** One piece of a leg: a thin four-sided box from a to b, wider at a. */
    private static void limb(PoseStack.Pose pose, VertexConsumer vertices, Vec3 a, Vec3 b, int light, double wa, double wb) {
        Vec3 way = b.subtract(a);
        Vec3 side = way.cross(Math.abs(way.y) > way.horizontalDistance() * 4 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(way).normalize();
        Vec3[] around = {side.add(up), up.subtract(side), side.add(up).scale(-1.0), side.subtract(up)};
        for (int i = 0; i < 4; i++) {
            Vec3 one = around[i];
            Vec3 two = around[(i + 1) % 4];
            Vec3 normal = one.add(two).normalize();
            corner(pose, vertices, a.add(one.scale(wa)), 0, 0, normal, light);
            corner(pose, vertices, b.add(one.scale(wb)), 0, 1, normal, light);
            corner(pose, vertices, b.add(two.scale(wb)), 1, 1, normal, light);
            corner(pose, vertices, a.add(two.scale(wa)), 1, 0, normal, light);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer vertices, Vec3 at, float u, float v, Vec3 normal, int light) {
        vertices.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
