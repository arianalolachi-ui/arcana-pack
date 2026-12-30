package dev.arcana.world.rest;

import dev.arcana.world.run.Fallen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stands in every rest room. Right-click brings every dead player back, for nothing and as often as you like. */
public final class WakingStoneBlock extends Block {

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public WakingStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            Fallen.wakeAll(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** It burns high while somebody is dead. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean needed = level.players().stream().anyMatch(Player::isSpectator);
        for (int i = 0; i < (needed ? 8 : 1); i++) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.3 + 0.4 * random.nextDouble(), pos.getY() + 1.0,
                    pos.getZ() + 0.3 + 0.4 * random.nextDouble(), 0, needed ? 0.05 + 0.1 * random.nextDouble() : 0.01, 0);
        }
    }
}
