package dev.arcana.materials.block;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A frozen liquid. The simulation doesn't look at it, as it doesn't move. Ice of plain water melts by itself where it
 * touches the open air, on Minecraft's own slow clock; the others wait for heat.
 */
public final class IceBlock extends MaterialBlock {

    public IceBlock(Properties properties, Material material) {
        super(properties, material);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (material() != Material.ICE) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && level.getBlockState(next).isAir()) {
                level.setBlock(pos, ModBlocks.state(material().thawed().id()), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
                return;
            }
        }
    }
}
