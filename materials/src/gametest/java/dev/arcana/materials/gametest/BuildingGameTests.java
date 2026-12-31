package dev.arcana.materials.gametest;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Contact;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.world.Shocks;
import dev.arcana.materials.world.Spray;
import dev.arcana.materials.world.Swimming;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Glue, cement and gold in a world. */
public final class BuildingGameTests {

    private static Block block(String name) {
        return ModBlocks.all().get(name);
    }

    private static int count(GameTestHelper t, Material m) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 6, 7)) {
            n += ModBlocks.of(t.getBlockState(pos)) == m ? 1 : 0;
        }
        return n;
    }

    /** A floor with a rim. */
    private static void tray(GameTestHelper t) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 3, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() == 1 || pos.getZ() % 7 == 0;
            t.setBlock(pos, edge ? Blocks.GLASS : Blocks.AIR);
        }
    }

    private static ServerPlayer join(GameTestHelper t, Vec3 at) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 there = t.absoluteVec(at);
        player.snapTo(there.x, there.y, there.z, 0.0f, 0.0f);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private static void leave(GameTestHelper t, ServerPlayer player) {
        t.getLevel().getServer().getPlayerList().remove(player);
    }

    @GameTest(maxTicks = 40)
    public void glueHolds(GameTestHelper t) {
        for (int x = 0; x < 8; x++) {
            for (int z : new int[]{1, 5}) {
                t.setBlock(x, 1, z, Blocks.STONE);
                for (int side = -1; side <= 1; side += 2) {
                    t.setBlock(x, 2, z + side, Blocks.GLASS);
                }
            }
            t.setBlock(x, 2, 1, block("glue"));
        }
        t.setBlock(7, 2, 1, Blocks.GLASS);
        LivingEntity stuck = Creatures.pig(t, new BlockPos(1, 2, 1));
        LivingEntity free = Creatures.pig(t, new BlockPos(1, 2, 5));
        t.assertTrue(Swimming.sticks(stuck) && !Swimming.sticks(free), "who is in glue");
        double from = stuck.getX();
        for (int i = 1; i <= 10; i++) {
            t.runAfterDelay(i, () -> {
                stuck.push(0.1, 0.0, 0.0);
                free.push(0.1, 0.0, 0.0);
            });
        }
        t.runAfterDelay(14, () -> {
            double slow = stuck.getX() - from;
            double fast = free.getX() - from;
            t.assertTrue(slow > 0.05 && slow < fast * 0.5, "glue holds: " + slow + " against " + fast);
            t.assertTrue(!Shocks.conducts(t.getLevel(), t.absolutePos(new BlockPos(3, 2, 1))), "and carries no electricity");
            t.succeed();
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 700)
    public void cementSets(GameTestHelper t) {
        tray(t);
        ServerPlayer near = join(t, new Vec3(0.5, 4, 0.5));
        double put = Spray.place(t.getLevel(), t.absoluteVec(new Vec3(4.5, 4.5, 4.5)), Material.CEMENT, 12);
        t.assertTrue(put == 12, "room for all of it: " + put);
        t.onEachTick(() -> {
            if (t.getTick() > 20 && count(t, Material.CEMENT) == 0) {
                leave(t, near);
                int set = count(t, Material.CONCRETE);
                t.assertTrue(t.getTick() > 60, "not at once: " + t.getTick() + ", set " + set);
                t.assertTrue(set >= 5 && set <= 19, "most of twelve blocks: " + set);
                t.succeed();
            }
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 60)
    public void goldIsPickedUp(GameTestHelper t) {
        tray(t);
        for (int x = 2; x <= 4; x++) {
            t.setBlock(x, 2, 3, block("gold_dust"));
        }
        t.setBlock(3, 2, 6, block("gold_dust"));
        ServerPlayer player = join(t, new Vec3(3.5, 3, 3.5));
        int had = Gold.get(player);
        t.runAfterDelay(15, () -> {
            int got = Gold.get(player) - had;
            Vec3 where = t.relativeVec(player.position());
            leave(t, player);
            t.assertTrue(got == 3 * Contact.GOLD_IN_A_BLOCK, "three blocks of it: " + got + ", left " + count(t, Material.GOLD) + ", at " + where + ", " + player.isAlive());
            t.assertTrue(count(t, Material.GOLD) == 1, "and they are gone, not the one further off");
            t.succeed();
        });
    }
}
