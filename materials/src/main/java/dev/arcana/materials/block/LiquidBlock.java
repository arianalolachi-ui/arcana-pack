package dev.arcana.materials.block;

import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A liquid: how full its cell is shows as its height, in eighths of a block. */
public final class LiquidBlock extends MaterialBlock {
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 1, Cells.FULL);

    public LiquidBlock(Properties properties, Material material) {
        super(properties, material);
        registerDefaultState(stateDefinition.any().setValue(FILL, Cells.FULL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILL);
    }

    /** Faces inside a pool are left out, but not the strip that shows above a lower neighbour. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState next, Direction side) {
        if (!next.is(this)) {
            return super.skipRendering(state, next, side);
        }
        return side == Direction.UP
                || next.getValue(FILL) >= (side == Direction.DOWN ? Cells.FULL : state.getValue(FILL));
    }
}
