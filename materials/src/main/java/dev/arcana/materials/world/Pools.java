package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Basin;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Pools of liquid, for whoever builds a world. */
public final class Pools {
    /** Half the width of the widest pool: with this, one never reaches further than the chunks around its own. */
    private static final int REACH = 14;

    private Pools() {
    }

    /**
     * Pours a liquid out at a free block. It runs down to the lowest ground near there and fills the hollow layer by
     * layer, flat and lying still from the start. Works while chunks are being made (up to the edge of what may be written) and
     * in a running world.
     *
     * @param cells the most blocks to use
     * @return how many it used, rounded up; 0 where nothing would stay, such as on open flat ground
     */
    public static int pour(WorldGenLevel level, BlockPos at, Material liquid, int cells) {
        if (liquid.kind() != Material.Kind.LIQUID) {
            throw new IllegalArgumentException(liquid + " is not a liquid");
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<int[]> pool = Basin.fill((x, y, z) -> {
            pos.set(x, y, z);
            if (level.isOutsideBuildHeight(pos) || !level.hasChunk(x >> 4, z >> 4) || !level.ensureCanWrite(pos)) {
                return Basin.Cell.AWAY;
            }
            return level.getBlockState(pos).isAir() ? Basin.Cell.FREE : Basin.Cell.SOLID;
        }, at.getX(), at.getY(), at.getZ(), cells, REACH);
        int used = 0;
        for (int[] c : pool) {
            level.setBlock(pos.set(c[0], c[1], c[2]), ModBlocks.state(Cells.of(liquid, c[3])),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            used += c[3];
        }
        return (used + Cells.FULL - 1) / Cells.FULL;
    }
}
