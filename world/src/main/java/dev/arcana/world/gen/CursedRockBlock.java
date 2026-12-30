package dev.arcana.world.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The wall between two parallel worlds. Red sparks where it is open to the air warn of it; {@code run/Curse} does the harm. */
public final class CursedRockBlock extends Block {

    private static final DustParticleOptions SPARK = new DustParticleOptions(0xD8263A, 0.9F);

    public CursedRockBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockPos beside = pos.relative(Direction.getRandom(random));
        if (random.nextInt(3) == 0 && level.getBlockState(beside).isAir()) {
            level.addParticle(SPARK, beside.getX() + random.nextDouble(), beside.getY() + random.nextDouble(),
                    beside.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
