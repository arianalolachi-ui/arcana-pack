package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.rules.PickUp;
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
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Only things you can use stand out. Ordinary blocks get no outline: terrain is scenery until a spell breaks it.
 * Blocks in the {@code arcana_staves:interactable} tag (chests, barrels, ender chests, shulker boxes) keep it, and a
 * item lying on the ground glows while you aim at it (client/mixin/MinecraftGlowMixin), if the use key takes it
 * (client/PickUpControls). In Creative, where walking over it does, only staffs glow.
 */
public final class InteractHighlight {

    public static final TagKey<Block> INTERACTABLE =
            TagKey.create(Registries.BLOCK, ArcanaStaves.id("interactable"));

    /** Items lie flat and small: this much slack around them, in blocks. */
    private static final double SLACK = 0.3;

    private static ItemEntity aimed;

    private InteractHighlight() {
    }

    public static void init() {
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            var level = Minecraft.getInstance().level;
            return level != null && level.getBlockState(outline.pos()).is(INTERACTABLE);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> aimed = findAimed(mc));
    }

    /** True for the item on the ground you are aiming at. */
    public static boolean glows(Entity entity) {
        return entity == aimed;
    }

    /** The item on the ground you are aiming at, or null. */
    static ItemEntity aimedAt() {
        return aimed;
    }

    private static ItemEntity findAimed(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return null;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 reach = eye.add(mc.player.getLookAngle().scale(PickUp.RANGE));
        AABB sweep = new AABB(eye, reach).inflate(1.0);
        ItemEntity best = null;
        Vec3 bestPoint = null;
        double bestDist = Double.MAX_VALUE;
        for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, sweep, e -> canGlow(mc, e))) {
            AABB box = e.getBoundingBox().inflate(SLACK);
            Optional<Vec3> p = box.contains(eye) ? Optional.of(eye) : box.clip(eye, reach);
            if (p.isPresent() && eye.distanceToSqr(p.get()) < bestDist) {
                best = e;
                bestPoint = p.get();
                bestDist = eye.distanceToSqr(p.get());
            }
        }
        // Someone standing in front of it, or a thing in a shop, comes first.
        if (best == null || mc.hitResult instanceof EntityHitResult hit
                && eye.distanceToSqr(hit.getLocation()) < bestDist) {
            return null;
        }
        // Not through walls.
        HitResult wall = mc.level.clip(
                new ClipContext(eye, bestPoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return wall.getType() == HitResult.Type.MISS ? best : null;
    }

    private static boolean canGlow(Minecraft mc, ItemEntity item) {
        return item.isAlive() && (item.getItem().getItem() instanceof StaffItem
                || PickUp.needsKey(mc.player, item.getItem()));
    }
}
