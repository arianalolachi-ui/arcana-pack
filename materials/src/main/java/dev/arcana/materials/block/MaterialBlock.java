package dev.arcana.materials.block;

import dev.arcana.materials.sim.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block that stands for one simulated material. It does nothing by itself: the simulation moves it.
 *
 * <p>It neither gives off nor blocks light, so moving thousands of them never starts a light update.
 */
public final class MaterialBlock extends Block {
    private final Material material;

    public MaterialBlock(Properties properties, Material material) {
        super(properties);
        this.material = material;
    }

    public Material material() {
        return material;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    /** No faces between two cells of the same material: far less for clients to draw. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState next, Direction side) {
        return next.is(this) || super.skipRendering(state, next, side);
    }

    /** Liquids, gases and flames can't be aimed at, so you can build, dig and pick through them. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (material.kind()) {
            case POWDER, SOLID -> Shapes.block();
            default -> Shapes.empty();
        };
    }
}
