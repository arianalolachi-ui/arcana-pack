package dev.arcana.materials.gametest;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.Cold;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Freezing and thawing in a world. */
public final class ColdGameTests {

    private static Block block(String name) {
        return ModBlocks.all().get(name);
    }

    /** A basin of glass, 6 by 6 and one deep. */
    private static void basin(GameTestHelper t, Block in) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 2, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() == 1 || pos.getZ() % 7 == 0;
            t.setBlock(pos, edge ? Blocks.GLASS : in);
        }
    }

    private static int count(GameTestHelper t, Material m) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 4, 7)) {
            n += ModBlocks.of(t.getBlockState(pos)) == m ? 1 : 0;
        }
        return n;
    }

    private static Vec3 middle(GameTestHelper t) {
        return t.absoluteVec(new Vec3(4, 2.9, 4));
    }

    @GameTest(maxTicks = 40)
    public void eachLiquidFreezesInItsWay(GameTestHelper t) {
        String[] liquids = {"flowing_water", "blood", "blight_sludge", "acid", "venom", "ooze", "molten_rock", "flame", "oil", "spirits", "quickwater"};
        String[] become = {"clear_ice", "blood_ice", "blight_ice", "acid_ice", "venom_ice", "ooze_ice", null, null, "oil", "spirits", "quickwater"};
        for (int i = 0; i < liquids.length; i++) {
            BlockPos pos = new BlockPos(i % 4 * 2, 2, i / 4 * 2);
            t.setBlock(pos, block(liquids[i]));
            Cold.around(t.getLevel(), Vec3.atCenterOf(t.absolutePos(pos)), 0.3);
            BlockState now = t.getBlockState(pos);
            Block want = become[i] != null ? block(become[i]) : liquids[i].equals("flame") ? Blocks.AIR : Blocks.BLACKSTONE;
            t.assertTrue(now.is(want), liquids[i] + " becomes " + now);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 40)
    public void aFilmMakesNoWater(GameTestHelper t) {
        int ice = 0;
        for (int n = 0; n < 400; n++) {
            ice += Cold.freeze(Cells.of(Material.WATER, 2), n / 400.0) == Material.ICE ? 1 : 0;
        }
        t.assertTrue(ModBlocks.of(Blocks.ICE.defaultBlockState()) == Material.ICE, "Minecraft's ice is ice too");
        t.assertTrue(ice == 100, "a quarter full is ice one time in four: " + ice);
        t.succeed();
    }

    @GameTest(maxTicks = 40)
    public void nobodyIsWalledIn(GameTestHelper t) {
        basin(t, block("flowing_water"));
        LivingEntity pig = Creatures.pig(t, new BlockPos(3, 2, 3));
        Cold.around(t.getLevel(), middle(t), 6);
        t.assertTrue(count(t, Material.ICE) >= 27 && count(t, Material.ICE) < 36, "the rest freezes: " + count(t, Material.ICE));
        t.assertTrue(t.getLevel().noCollision(pig), "not where someone is");
        t.succeed();
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 100)
    public void coldSpellsFreeze(GameTestHelper t) {
        basin(t, block("flowing_water"));
        // Rime Field, lying in the basin.
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        CastManager.fireFrom(player, middle(t), new Vec3(0, -1, 0), Spells.RIME_FIELD, Mods.NONE);
        t.runAfterDelay(30, () -> {
            t.getLevel().getServer().getPlayerList().remove(player);
            t.assertTrue(count(t, Material.ICE) > 12, "a field of frost freezes the water in it: " + count(t, Material.ICE));
            t.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void frostEnemiesFreeze(GameTestHelper t) {
        basin(t, block("flowing_water"));
        LivingEntity adept = Creatures.still(t, BestiaryEntities.of(EnemyType.FROST_ADEPT), new Vec3(0.5, 3, 0.5));
        Vec3 from = t.absoluteVec(new Vec3(4, 4.5, 4));
        Shots.launch(adept, EnemyShot.FROST_BALL, from, new Vec3(0, -0.5, 0));
        t.succeedWhen(() -> t.assertTrue(count(t, Material.ICE) > 3, "a frost ball freezes what it bursts on"));
    }

    @GameTest(maxTicks = 40)
    public void iceMeltsInTheOpen(GameTestHelper t) {
        t.setBlock(1, 2, 1, block("clear_ice"));
        t.setBlock(5, 2, 1, block("blood_ice"));
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 4, 4, 3, 6)) {
            t.setBlock(pos, pos.equals(new BlockPos(3, 2, 5)) ? block("clear_ice") : Blocks.GLASS);
        }
        for (BlockPos pos : new BlockPos[]{new BlockPos(1, 2, 1), new BlockPos(5, 2, 1), new BlockPos(3, 2, 5)}) {
            t.getBlockState(pos).randomTick(t.getLevel(), t.absolutePos(pos), t.getLevel().getRandom());
        }
        t.assertTrue(t.getBlockState(new BlockPos(1, 2, 1)).is(block("flowing_water")), "plain ice melts by itself");
        t.assertTrue(t.getBlockState(new BlockPos(5, 2, 1)).is(block("blood_ice")), "frozen blood waits for heat");
        t.assertTrue(t.getBlockState(new BlockPos(3, 2, 5)).is(block("clear_ice")), "and so does ice with no air at it");
        t.succeed();
    }

    @GameTest(maxTicks = 60)
    public void whatIceDoesToTheTouch(GameTestHelper t) {
        t.setBlock(1, 1, 1, block("clear_ice"));
        t.setBlock(6, 1, 1, block("acid_ice"));
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 5, 2, 2, 7)) {
            t.setBlock(pos, pos.getX() == 1 && pos.getZ() == 6 && pos.getY() > 0 ? block("rimeblood") : Blocks.GLASS);
        }
        LivingEntity safe = Creatures.pig(t, new BlockPos(1, 2, 1));
        LivingEntity bitten = Creatures.pig(t, new BlockPos(6, 2, 1));
        LivingEntity cold = Creatures.pig(t, new BlockPos(1, 1, 6));
        t.succeedWhen(() -> {
            t.assertTrue(bitten.getLastDamageSource() != null && bitten.getLastDamageSource().is(ModDamage.ACID), "frozen acid bites");
            t.assertTrue(cold.getLastDamageSource() != null && cold.getLastDamageSource().is(ModDamage.COLD), "rimeblood is cold");
            t.assertTrue(safe.getHealth() == safe.getMaxHealth(), "plain ice is only ice");
        });
    }

    @GameTest(maxTicks = 20)
    public void iceBleedsCold(GameTestHelper t) {
        t.assertTrue(Bleeding.of(Creatures.still(t, BestiaryEntities.of(EnemyType.RIMESKULL), new Vec3(3, 3, 3))) == Material.RIME,
                "things of ice bleed cold");
        t.succeed();
    }
}
