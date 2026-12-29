package dev.arcana.perks.altar;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Right-click: other perks at the altar next to it. It costs gold, twice as much every time ({@link PerkAltars#buyReroll}). */
public final class RerollStoneBlock extends Block {

    public RerollStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            PerkAltars.buyReroll(server, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
