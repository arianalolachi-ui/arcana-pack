package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cold, for spells, enemies and whatever else brings it: freezes the liquids around a spot, turns molten rock to rock
 * and puts out flames ({@link Material#frozen()}). What it does to creatures is up to the caller.
 */
public final class Cold {
    /** The farthest it reaches, in blocks: as far as Noita's field of frost. */
    public static final double REACH = 8.0;
    /** Blocks looked at and changed a tick in one dimension. A field that lasts gets to the rest a moment later. */
    private static final int LOOKS = 12_000;
    private static final int CHANGES = 768;

    private long tick = -1;
    private int looks;
    private int changes;

    Cold() {
    }

    /**
     * Freezes what is within a radius. Where a creature is it stays liquid, so nobody is walled in.
     *
     * @return how many blocks changed
     */
    public static int around(ServerLevel level, Vec3 at, double radius) {
        LevelSim sim = Simulations.of(level);
        return sim == null ? 0 : sim.cold().freeze(level, at, Math.min(radius, REACH));
    }

    private int freeze(ServerLevel level, Vec3 at, double radius) {
        if (tick != level.getGameTime()) {
            tick = level.getGameTime();
            looks = 0;
            changes = 0;
        }
        AABB box = AABB.ofSize(at, radius * 2, radius * 2, radius * 2);
        List<LivingEntity> bodies = null;
        int before = changes;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            if (looks++ >= LOOKS || changes >= CHANGES) {
                break;
            }
            if (new AABB(pos).distanceToSqr(at) > radius * radius || !level.isLoaded(pos)) {
                continue;
            }
            byte cell = ModBlocks.cell(level.getBlockState(pos));
            Material to = Cells.material(cell).frozen();
            if (to == null) {
                continue;
            }
            if (to != Material.AIR) {
                if (bodies == null) {
                    bodies = level.getEntitiesOfClass(LivingEntity.class, box.inflate(1.0), e -> !e.isSpectator());
                }
                AABB block = new AABB(pos);
                if (bodies.stream().anyMatch(b -> b.getBoundingBox().intersects(block))) {
                    continue;
                }
            }
            Loose.put(level, pos, turned(level.getRandom().nextDouble(), cell, to));
            changes++;
        }
        return changes - before;
    }

    /** A thin film can't become a whole block of ice, or water would come out of nothing: it does as often as it is full. */
    private static Material turned(double roll, byte cell, Material to) {
        return roll * Cells.FULL < Cells.amount(cell) ? to : Material.AIR;
    }

    /** What cold makes of one block, or null if nothing. @param roll 0 to 1 */
    public static Material freeze(byte cell, double roll) {
        Material to = Cells.material(cell).frozen();
        return to == null ? null : turned(roll, cell, to);
    }
}
