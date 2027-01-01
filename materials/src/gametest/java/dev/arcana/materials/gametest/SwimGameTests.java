package dev.arcana.materials.gametest;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.world.Swimming;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Liquids slow, hold up and carry. The liquids in these tests hardly move. */
public final class SwimGameTests {

    /** A shaft of glass, 3 by 3 inside and 7 deep, full of something. */
    private static void shaft(GameTestHelper t, int x0, Block in) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, 0, 0, x0 + 2, 7, 2)) {
            boolean inside = pos.getX() == x0 + 1 && pos.getZ() == 1 && pos.getY() > 0;
            t.setBlock(pos, inside ? in : Blocks.GLASS);
        }
    }

    @GameTest(maxTicks = 60)
    public void liquidsBreakAFall(GameTestHelper t) {
        shaft(t, 0, ModBlocks.all().get("oil"));
        shaft(t, 4, Blocks.AIR);
        LivingEntity in = Creatures.pig(t, new BlockPos(1, 6, 1));
        LivingEntity out = Creatures.pig(t, new BlockPos(5, 6, 1));
        in.setPos(t.absoluteVec(new Vec3(1.5, 6.0, 1.5)));
        t.startSequence().thenExecuteAfter(10, () -> {
            double sank = t.absoluteVec(new Vec3(0, 6, 0)).y - in.getY();
            double fell = t.absoluteVec(new Vec3(0, 6, 0)).y - out.getY();
            t.assertTrue(Swimming.share(in) > 0.99 && Swimming.share(out) == 0, "one is in it, the other isn't");
            t.assertTrue(sank > 0.1 && sank < 1.5 && fell > 3, "it sinks slowly: " + sank + ", in the air " + fell);
            t.assertTrue(in.fallDistance == 0, "and won't be hurt by the ground");
        }).thenSucceed();
    }

    @GameTest(maxTicks = 60)
    public void aStreamCarries(GameTestHelper t) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 3, 2)) {
            t.setBlock(pos, pos.getY() == 1 || pos.getZ() != 1 ? Blocks.GLASS : Blocks.AIR);
        }
        // Someone in another test may be near enough for the water to run off, so it is poured again all the time.
        for (int i = 0; i < 30; i++) {
            t.runAfterDelay(i, () -> {
                for (int x = 0; x < 7; x++) { // an eighth lower every block, like a real stream
                    t.getLevel().setBlock(t.absolutePos(new BlockPos(x, 2, 1)), ModBlocks.state(Cells.of(Material.WATER, 8 - x)), 2);
                }
            });
        }
        LivingEntity pig = Creatures.pig(t, new BlockPos(1, 2, 1));
        t.startSequence().thenExecuteAfter(30, () -> {
            double way = pig.getX() - t.absoluteVec(new Vec3(1.5, 0, 0)).x;
            t.assertTrue(way > 0.4 && way < 5, "it is carried downstream: " + way);
        }).thenSucceed();
    }

    /** Pressed against a wall in the shallows, it stays down instead of hopping up and down. */
    @GameTest(maxTicks = 60)
    public void noHoppingInTheShallows(GameTestHelper t) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 4, 4)) {
            boolean edge = pos.getX() % 4 == 0 || pos.getY() == 1 || pos.getZ() % 4 == 0;
            t.getLevel().setBlock(t.absolutePos(pos), edge ? Blocks.GLASS.defaultBlockState()
                    : pos.getY() == 2 ? ModBlocks.state(Cells.of(Material.WATER, 8)) : Blocks.AIR.defaultBlockState(), 2);
        }
        LivingEntity husk = Creatures.still(t, EntityTypes.HUSK, new Vec3(1.5, 2, 2.5));
        double[] top = {0};
        t.onEachTick(() -> {
            husk.setDeltaMovement(husk.getDeltaMovement().add(-0.1, 0, 0));
            top[0] = Math.max(top[0], husk.getY() - t.absoluteVec(new Vec3(0, 2, 0)).y);
        });
        t.startSequence().thenExecuteAfter(40, () -> t.assertTrue(top[0] < 0.1, "it stays on the ground: " + top[0]))
                .thenSucceed();
    }

    @GameTest(maxTicks = 60)
    public void stillWaterCarriesNobody(GameTestHelper t) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 2, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() == 1 || pos.getZ() % 7 == 0;
            t.getLevel().setBlock(t.absolutePos(pos), edge ? Blocks.GLASS.defaultBlockState()
                    : ModBlocks.state(Cells.of(Material.WATER, 7 + (pos.getX() + pos.getZ()) % 2)), 2);
        }
        LivingEntity pig = Creatures.pig(t, new BlockPos(3, 2, 3));
        Vec3 from = pig.position();
        t.startSequence().thenExecuteAfter(30, () -> t.assertTrue(pig.position().distanceTo(from) < 0.05,
                "a level pool leaves it where it is: " + pig.position().distanceTo(from))).thenSucceed();
    }

    @GameTest(maxTicks = 60)
    public void magesHover(GameTestHelper t) {
        shaft(t, 0, ModBlocks.all().get("flowing_water"));
        var mage = Creatures.still(t, BestiaryEntities.of(EnemyType.STORM_ADEPT), new Vec3(1.5, 3.0, 1.5));
        t.startSequence().thenExecuteAfter(30, () -> {
            double y = mage.getY() - t.absoluteVec(new Vec3(0, 3, 0)).y;
            t.assertTrue(Math.abs(y) < 1.0, "a mage neither sinks nor rises much: " + y);
            mage.discard();
        }).thenSucceed();
    }
}
