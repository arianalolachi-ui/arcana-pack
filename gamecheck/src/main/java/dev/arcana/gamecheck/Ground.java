package dev.arcana.gamecheck;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Keeps the player on the test world's flat ground. Spells leave craters in it. Places in a scenario count from the
 * player ("~30 ~ ~"), so from inside a crater the player would be put into the earth, and the next scene built there.
 * Only the world the scenario starts in has such ground: the descent's caves are left alone.
 */
final class Ground {

    private final ResourceKey<Level> home;
    private final int height;

    /** The ground is where the player stands when the scenario starts, unless that is in the caves (autostart). */
    Ground(ServerPlayer player) {
        this.home = player.level().dimension() == Level.OVERWORLD ? Level.OVERWORLD : null;
        this.height = player.blockPosition().getY();
    }

    /** Below the ground, in the world that has one. */
    boolean isBelow(ServerPlayer player) {
        return !player.isSpectator() && player.level().dimension() == home && player.getY() < height - 0.01;
    }

    int height() {
        return height;
    }

    /** After a move: never below the ground, with missing ground under the feet put back, and lifted out of blocks. */
    void settle(ServerPlayer player, String where) {
        if (player.isSpectator() || player.level().dimension() != home) {
            return;
        }
        ServerLevel level = player.level();
        double from = player.getY();
        if (isBelow(player)) {
            player.teleportTo(player.getX(), height, player.getZ());
        }
        if (player.blockPosition().getY() == height) {
            BlockPos feet = player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, -1, 1))) {
                if (level.getBlockState(pos).isAir()) {
                    level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }
        for (int up = 0; up < 16 && !level.noCollision(player); up++) {
            player.teleportTo(player.getX(), Math.floor(player.getY()) + 1, player.getZ());
        }
        if (player.getY() != from) {
            System.out.println("[gamecheck] " + where + ": lifted the player, from " + from + " to " + player.getY());
        }
    }
}
