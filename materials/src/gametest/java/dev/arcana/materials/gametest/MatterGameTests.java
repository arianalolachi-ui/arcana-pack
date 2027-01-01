package dev.arcana.materials.gametest;

import net.minecraft.util.RandomSource;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.Loose;
import dev.arcana.materials.world.Pools;
import dev.arcana.materials.world.Simulations;
import dev.arcana.materials.world.Spray;
import dev.arcana.materials.world.StainEffects;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Where loose matter comes from: wounds, blasts, digging, and pools poured out by the world. */
public final class MatterGameTests {

    private static int count(GameTestHelper helper, String... names) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            for (String name : names) {
                if (helper.getBlockState(pos).is(ModBlocks.all().get(name))) {
                    n++;
                }
            }
        }
        return n;
    }

    /** How much of a liquid is in the room, in blocks. */
    private static double amount(GameTestHelper helper, Material liquid) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            byte cell = ModBlocks.cell(helper.getBlockState(pos));
            n += Cells.material(cell) == liquid ? Cells.amount(cell) : 0;
        }
        return n / (double) Cells.FULL;
    }

    /** Nobody is near these checks, and matter only moves near players. */
    private static void keepActive(GameTestHelper helper, String who, boolean on) {
        Simulations.of(helper.getLevel()).keepActive(who, on ? BoundingBox.fromCorners(
                helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(7, 7, 7))) : null);
    }

    private static void room(GameTestHelper helper, Block walls) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() % 7 == 0 || pos.getZ() % 7 == 0;
            helper.setBlock(pos, edge ? walls : Blocks.AIR);
        }
    }

    @GameTest(maxTicks = 100)
    public void creaturesBleed(GameTestHelper helper) {
        room(helper, Blocks.GLASS);
        ServerLevel level = helper.getLevel();
        LivingEntity pig = Creatures.pig(helper, new BlockPos(2, 1, 2));
        LivingEntity near = Creatures.still(helper, EntityTypes.CHICKEN, Vec3.atBottomCenterOf(new BlockPos(3, 1, 2)));
        LivingEntity cow = Creatures.still(helper, EntityTypes.COW, Vec3.atBottomCenterOf(new BlockPos(5, 1, 5)));
        helper.assertTrue(Bleeding.of(pig) == Material.BLOOD && Bleeding.of(cow) == Material.LAVA
                && Bleeding.of(near) == null, "what bleeds what comes from the tags");
        near.hurtServer(level, level.damageSources().generic(), 1);
        helper.assertTrue(!StainEffects.of(near).any(), "what has no blood doesn't bleed");
        pig.hurtServer(level, level.damageSources().generic(), pig.getMaxHealth() * 0.5F);
        helper.assertTrue(StainEffects.of(pig).has(Stain.BLOODIED) && StainEffects.of(near).has(Stain.BLOODIED),
                "a wound stains the wounded and who stands next to them");
        for (int i = 0; i < 12; i++) {
            // A fresh one each time: a hit protects from the next for half a second.
            LivingEntity other = Creatures.pig(helper, new BlockPos(2, 1, 5));
            other.hurtServer(level, level.damageSources().generic(), other.getMaxHealth() * 0.5F);
            other.discard();
        }
        double blood = amount(helper, Material.BLOOD);
        helper.assertTrue(blood >= 3 && blood <= 24 && count(helper, "blood") > blood, "some of it is real, " + blood);
        Bleeding.change(pig, Material.SLIME);
        helper.assertTrue(Bleeding.of(pig) == Material.SLIME, "a perk can change it");
        Bleeding.change(pig, null);
        helper.assertTrue(Bleeding.of(pig) == Material.BLOOD, "and change it back");
        for (BlockPos pos : BlockPos.betweenClosed(4, 1, 4, 6, 2, 6)) {
            helper.setBlock(pos, ModBlocks.all().get("molten_rock"));
        }
        // Blood on top of it, which cools it to rock where the cow stands.
        for (BlockPos pos : BlockPos.betweenClosed(4, 3, 4, 6, 3, 6)) {
            helper.setBlock(pos, ModBlocks.all().get("blood"));
        }
        keepActive(helper, "bleed", true);
        helper.startSequence().thenExecuteAfter(25, () -> {
            keepActive(helper, "bleed", false);
            helper.assertTrue(amount(helper, Material.LAVA) < 18, "blood cools molten rock");
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth() && !cow.isOnFire(),
                    "molten rock doesn't hurt who bleeds it, nor smother it when it cools: " + cow.getLastDamageSource());
            // Where it is now: the molten rock that ran off took it along.
            level.setBlockAndUpdate(BlockPos.containing(cow.position()), Blocks.BLACKSTONE.defaultBlockState());
            level.setBlockAndUpdate(BlockPos.containing(cow.getEyePosition()), Blocks.BLACKSTONE.defaultBlockState());
        }).thenExecuteAfter(15, () -> {
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth()
                    && !level.getBlockState(BlockPos.containing(cow.getEyePosition())).is(Blocks.BLACKSTONE), "it breaks out of cooled rock");
            cow.discard();
        }).thenSucceed();
    }

    @GameTest(maxTicks = 60)
    public void blastsThrowMatter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper, Blocks.BEDROCK);
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 3, 6)) {
            helper.setBlock(pos, pos.getY() == 3 ? ModBlocks.all().get("flowing_water")
                    : pos.getY() == 2 ? Blocks.STONE : Blocks.DIRT);
        }
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3)));
        level.explode(null, at.x, at.y, at.z, 4F, Level.ExplosionInteraction.TNT);
        int left = 0;
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 6, 6)) {
            left += helper.getBlockState(pos).is(Blocks.STONE) || helper.getBlockState(pos).is(Blocks.DIRT) ? 1 : 0;
        }
        int loose = count(helper, "rubble", "loose_earth");
        helper.assertTrue(count(helper, "flowing_water") == 36, "a blast destroys no water, "
                + count(helper, "flowing_water"));
        helper.assertTrue(72 - left >= 20 && loose >= 1 && loose < (72 - left) / 2,
                "a little of the ground flies off: " + loose + " of " + (72 - left));
        helper.succeed();
    }

    @GameTest(maxTicks = 300)
    public void blastsLightOil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper, Blocks.BEDROCK);
        keepActive(helper, "oil", true);
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 1, 6)) {
            helper.setBlock(pos, ModBlocks.all().get("oil"));
        }
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
        level.explode(null, at.x, at.y, at.z, 3F, Level.ExplosionInteraction.TNT);
        helper.assertTrue(count(helper, "flame") > 0, "a blast lights oil");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(count(helper, "oil") <= 18 && count(helper, "flame") == 0, "and it burns down but for some splashes, left " + count(helper, "oil") + ", flames " + count(helper, "flame")))
                .thenExecute(() -> keepActive(helper, "oil", false)).thenSucceed();
    }

    @GameTest(maxTicks = 40)
    public void diggingLeavesLittle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LivingEntity digger = Creatures.pig(helper, new BlockPos(3, 7, 3));
        int loose = 0;
        for (int round = 0; round < 3; round++) {
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 5, 7)) {
                helper.setBlock(pos, Blocks.STONE);
            }
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 5, 7)) {
                level.destroyBlock(helper.absolutePos(pos), false, digger);
            }
            loose += count(helper, "rubble");
        }
        helper.assertTrue(loose > 10 && loose < 110, "about one block in 25 stays as rubble, " + loose + " of 1152");
        helper.setBlock(1, 1, 1, ModBlocks.all().get("flowing_water"));
        helper.assertTrue(!level.destroyBlock(helper.absolutePos(new BlockPos(1, 1, 1)), false, digger),
                "nobody digs a hole in water");
        helper.assertTrue(Loose.of(Blocks.SAND.defaultBlockState()) == Material.SAND
                && Loose.of(Blocks.GRASS_BLOCK.defaultBlockState()) == Material.LOOSE_EARTH
                && Loose.of(Blocks.STONE.defaultBlockState()) == Material.RUBBLE
                && Loose.of(Blocks.OAK_LOG.defaultBlockState()) == null
                && Loose.of(Blocks.GLASS.defaultBlockState()) == null, "each kind of ground leaves its own");
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void spellsPlaceMatter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper, Blocks.GLASS);
        Material oil = ModBlocks.material("oil");
        helper.assertTrue(oil == Material.OIL && ModBlocks.material("nothing") == null, "materials go by block name");
        double put = Spray.place(level, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))), oil, 20);
        helper.assertTrue(put == 20 && count(helper, "oil") == 20, "a splash of twenty blocks, " + put);
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 3, 3)).is(ModBlocks.all().get("oil"))
                && helper.getBlockState(new BlockPos(6, 6, 6)).isAir(), "around the spot");
        put = Spray.place(level, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))), Material.SMOKE, 500);
        helper.assertTrue(count(helper, "oil") == 20 && count(helper, "smoke") + 20 <= 216 && put > 150,
                "only air gives way, " + put);
        room(helper, Blocks.GLASS);
        put = Spray.place(level, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))), oil, 0.25);
        put += Spray.place(level, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))), oil, 0.5);
        helper.assertTrue(put == 0.75 && count(helper, "oil") == 1 && amount(helper, oil) == 0.75,
                "a little and a little more fill one block up, " + put);
        room(helper, Blocks.GLASS);
        put = Spray.spray(level, RandomSource.create(7), Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 3, 3))), new Vec3(1, 0, 0), 0.2, 5,
                Material.ACID, 4);
        double far = 0;
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 1, 6, 6, 6)) {
            byte cell = ModBlocks.cell(helper.getBlockState(pos));
            far += Cells.material(cell) == Material.ACID ? Cells.amount(cell) / 8.0 : 0;
        }
        helper.assertTrue(put == 4 && amount(helper, Material.ACID) == put && far == put, "a spray goes the way it is aimed, "
                + far + " of " + put);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void poolsLieStill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper, Blocks.GLASS);
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                helper.setBlock(x, 1, z, x > 2 && x < 6 && z > 2 && z < 6 ? Blocks.AIR : Blocks.GLASS);
            }
        }
        keepActive(helper, "pool", true);
        int poured = Pools.pour(level, helper.absolutePos(new BlockPos(1, 5, 1)), Material.ACID, 20);
        helper.assertTrue(poured == 18 && amount(helper, Material.ACID) == 18, "the hollow is full, and what is left "
                + "lies a quarter deep over the whole floor: " + poured);
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 6, 6)) {
            if (helper.getBlockState(pos).is(ModBlocks.all().get("acid"))) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
        helper.assertTrue(Pools.pour(level, helper.absolutePos(new BlockPos(1, 5, 1)), Material.ACID, 9) == 9,
                "nine blocks fit it exactly");
        helper.setBlock(1, 1, 1, Blocks.AIR);
        helper.assertTrue(Pools.pour(level, helper.absolutePos(new BlockPos(1, 5, 1)), Material.BLOOD, 5) == 1,
                "it finds the hole it is poured over");
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 5, 1, 5)) {
            helper.setBlock(pos, ModBlocks.all().get("oil"));
        }
        helper.startSequence().thenExecuteAfter(40, () ->
                helper.assertTrue(count(helper, "oil") == 9 && helper.getBlockState(new BlockPos(3, 1, 3))
                        .is(ModBlocks.all().get("oil")), "a pool stays where it was put"))
                .thenExecute(() -> keepActive(helper, "pool", false)).thenSucceed();
    }
}
