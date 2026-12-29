package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Only things you can use stand out. Ordinary blocks get no outline: terrain is scenery until a spell breaks it.
 * Blocks in the {@code arcana_staves:interactable} tag (chests, barrels, ender chests, shulker boxes) keep it, and a
 * staff lying on the ground glows while you aim at it (client/mixin/MinecraftGlowMixin).
 */
public final class InteractHighlight {

    public static final TagKey<Block> INTERACTABLE =
            TagKey.create(Registries.BLOCK, ArcanaStaves.id("interactable"));

    /** How far away a staff on the ground can be aimed at, in blocks. */
    private static final double STAFF_RANGE = 4.5;
    /** Staves lie flat and small: this much slack around them, in blocks. */
    private static final double STAFF_SLACK = 0.3;

    private static Entity aimedStaff;

    private InteractHighlight() {
    }

    public static void init() {
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            var level = Minecraft.getInstance().level;
            return level != null && level.getBlockState(outline.pos()).is(INTERACTABLE);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> aimedStaff = findAimedStaff(mc));
    }

    /** True for the staff on the ground you are aiming at. */
    public static boolean glows(Entity entity) {
        return entity == aimedStaff;
    }

    private static Entity findAimedStaff(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return null;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 reach = eye.add(mc.player.getLookAngle().scale(STAFF_RANGE));
        AABB sweep = new AABB(eye, reach).inflate(1.0);
        Entity best = null;
        Vec3 bestPoint = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : mc.level.getEntities(mc.player, sweep, InteractHighlight::isStaff)) {
            AABB box = e.getBoundingBox().inflate(STAFF_SLACK);
            Optional<Vec3> p = box.contains(eye) ? Optional.of(eye) : box.clip(eye, reach);
            if (p.isPresent() && eye.distanceToSqr(p.get()) < bestDist) {
                best = e;
                bestPoint = p.get();
                bestDist = eye.distanceToSqr(p.get());
            }
        }
        if (best == null) {
            return null;
        }
        // Not through walls.
        HitResult wall = mc.level.clip(
                new ClipContext(eye, bestPoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return wall.getType() == HitResult.Type.MISS ? best : null;
    }

    private static boolean isStaff(Entity e) {
        return e instanceof ItemEntity item && item.isAlive() && item.getItem().getItem() instanceof StaffItem;
    }
}
