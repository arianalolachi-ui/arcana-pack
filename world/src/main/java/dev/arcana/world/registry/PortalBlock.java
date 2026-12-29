package dev.arcana.world.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The glowing pool that takes you down. It only looks like something; run/Runs moves whoever steps in. */
final class PortalBlock extends Block {

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);
    private static final ParticleOptions GLOW = new DustParticleOptions(0x4FE0C8, 1.1F);

    PortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(GLOW, pos.getX() + random.nextDouble(), pos.getY() + 0.8 + 2.2 * random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0, 0.05, 0);
        }
    }
}
