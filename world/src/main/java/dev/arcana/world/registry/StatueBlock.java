package dev.arcana.world.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A statue three blocks high that looks somewhere. Its models look north. If one part breaks, all of it does. */
public final class StatueBlock extends Block {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** From the plinth, 0, to the hood, 2. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);

    private static final VoxelShape[] SHAPES = {Block.box(1, 0, 1, 15, 16, 15), Block.box(2, 0, 2, 14, 16, 14),
            Block.box(3, 0, 3, 13, 15, 14)};

    StatueBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.WEST).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    /** It looks at whoever puts it there. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        for (int up = 1; up <= 2; up++) {
            BlockPos above = context.getClickedPos().above(up);
            if (!context.getLevel().isInsideBuildHeight(above.getY()) || !context.getLevel().getBlockState(above).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        for (int part = 1; part <= 2; part++) {
            level.setBlock(pos.above(part), state.setValue(PART, part), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
                                     BlockPos neighbour, BlockState there, RandomSource random) {
        int part = state.getValue(PART) + side.getStepY();
        boolean mine = side.getAxis() == Direction.Axis.Y && part >= 0 && part <= 2;
        return !mine || there.is(this) && there.getValue(PART) == part ? state : Blocks.AIR.defaultBlockState();
    }
}
