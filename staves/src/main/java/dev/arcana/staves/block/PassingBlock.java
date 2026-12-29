package dev.arcana.staves.block;

import dev.arcana.staves.ArcanaStaves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Solid light that goes away by itself after {@link #TICKS}. Nothing breaks it before that. The wait is a block tick, so
 * it is saved with the chunk: a wall left behind when the world closes still goes away.
 */
public final class PassingBlock extends Block {

    public static final int TICKS = 100;

    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, ArcanaStaves.id("passing_light"));
    public static final PassingBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY,
            new PassingBlock(BlockBehaviour.Properties.of().setId(KEY).noLootTable().strength(-1.0F, 3600000.0F)
                    .sound(BlockSoundSets.GLASS).mapColor(MapColor.COLOR_PURPLE).lightLevel(state -> 8).randomTicks()
                    .isValidSpawn((state, level, pos, type) -> false)));

    private PassingBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static void init() {
        // loading the class registers the block
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        level.scheduleTick(pos, this, TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    /** In case one was put there without its block tick, as by a copied chunk. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            tick(state, level, pos, random);
        }
    }
}
