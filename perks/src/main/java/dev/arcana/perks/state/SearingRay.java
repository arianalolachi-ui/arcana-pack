package dev.arcana.perks.state;

import dev.arcana.perks.engine.PerkBody;
import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.StaffGeometry;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;

/**
 * The Searing Ray perk: a short ray out of the held staff, always on. It burns everything along it and cuts into the
 * block it ends on. Bounded: every {@link #BURN_TICKS} ticks one look for targets and one block at most.
 */
public final class SearingRay {

    private static final int BURN_TICKS = 4;
    private static final int DRAW_TICKS = 2;
    private static final double WIDTH = 0.25;
    private static final double SPARK_GAP = 0.5;
    /** Hardest block it cuts: deepslate is 3, obsidian 50. */
    private static final float CUTS = 3.0F;
    private static final DustParticleOptions SPARK = new DustParticleOptions(0x9CFF5A, 0.7F);

    private SearingRay() {
    }

    public static void tick(ServerPlayer player, int now) {
        if (now % DRAW_TICKS != 0 || player.isSpectator() || !player.isAlive()
                || !(player.getMainHandItem().getItem() instanceof StaffItem)) {
            return;
        }
        int copies = Collections.frequency(PerkManager.taken(player), Perks.SEARING_RAY.id());
        if (copies == 0) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 from = StaffGeometry.castOrigin(player);
        Vec3 aim = StaffGeometry.aimFrom(player, from);
        BlockHitResult wall = level.clip(new ClipContext(from, from.add(aim.scale(PerkBody.rayLength(copies))),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 to = wall.getLocation();
        double length = from.distanceTo(to);
        for (double d = SPARK_GAP; d < length; d += SPARK_GAP) {
            Vec3 at = from.add(aim.scale(d));
            level.sendParticles(SPARK, at.x, at.y, at.z, 1, 0.01, 0.01, 0.01, 0.0);
        }
        if (now % BURN_TICKS == 0) {
            burn(player, level, from, to, (float) PerkBody.rayDamage(copies));
            if (wall.getType() != HitResult.Type.MISS) {
                cut(player, level, wall.getBlockPos());
            }
        }
    }

    private static void burn(ServerPlayer player, ServerLevel level, Vec3 from, Vec3 to, float damage) {
        for (Entity e : level.getEntities(player, new AABB(from, to).inflate(1.0), e -> e instanceof LivingEntity
                && e.isAlive() && (CastManager.FRIENDLY_FIRE || !(e instanceof Player)))) {
            AABB box = e.getBoundingBox().inflate(WIDTH);
            if (box.contains(from) || box.clip(from, to).isPresent()) {
                e.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
            }
        }
    }

    private static void cut(ServerPlayer player, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (!state.isAir() && !state.hasBlockEntity() && hardness >= 0.0F && hardness <= CUTS
                && level.mayInteract(player, pos)) {
            level.destroyBlock(pos, true, player);
        }
    }
}
