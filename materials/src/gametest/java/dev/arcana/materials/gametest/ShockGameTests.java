package dev.arcana.materials.gametest;

import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.world.Shocks;
import dev.arcana.materials.world.Simulations;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Electricity: what carries it, whom it hurts, and what starts it. */
public final class ShockGameTests {

    /** A basin of glass, 6 by 6 and one deep, with something in it. */
    private static void basin(GameTestHelper t, Block in) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 2, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() == 1 || pos.getZ() % 7 == 0;
            t.setBlock(pos, edge ? Blocks.GLASS : in);
        }
    }

    private static Block water() {
        return ModBlocks.all().get("flowing_water");
    }

    private static boolean shocked(LivingEntity creature) {
        return creature.getLastDamageSource() != null && creature.getLastDamageSource().is(ModDamage.SHOCK);
    }

    private static BlockPos at(GameTestHelper t, int x, int y, int z) {
        return t.absolutePos(new BlockPos(x, y, z));
    }

    @GameTest(maxTicks = 60)
    public void waterCarriesIt(GameTestHelper t) {
        basin(t, water());
        t.setBlock(6, 2, 1, Blocks.STONE);
        LivingEntity wet = Creatures.pig(t, new BlockPos(5, 2, 5));
        LivingEntity dry = Creatures.pig(t, new BlockPos(6, 3, 1));
        double walks = wet.getAttributeValue(Attributes.MOVEMENT_SPEED);
        t.assertTrue(Shocks.at(t.getLevel(), at(t, 1, 2, 1), Shocks.STRONG, null), "water takes it");
        t.startSequence().thenExecuteAfter(9, () -> {
            t.assertTrue(shocked(wet) && wet.getHealth() < wet.getMaxHealth(), "it hurts who stands in it across the basin");
            t.assertTrue(Shocks.isStunned(wet) && wet.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "and holds them");
            t.assertTrue(!shocked(dry) && !Shocks.isStunned(dry), "not who stands on a stone in it");
        }).thenExecuteAfter(20, () -> {
            t.assertTrue(!Shocks.isStunned(wet) && wet.getAttributeValue(Attributes.MOVEMENT_SPEED) == walks, "only for a moment");
            t.assertTrue(wet.getHealth() >= wet.getMaxHealth() - 5.01F, "and one discharge hurts once: " + wet.getHealth());
        }).thenSucceed();
    }

    @GameTest(maxTicks = 40)
    public void oilDoesNot(GameTestHelper t) {
        basin(t, ModBlocks.all().get("oil"));
        LivingEntity pig = Creatures.pig(t, new BlockPos(3, 2, 3));
        t.assertTrue(!Shocks.at(t.getLevel(), at(t, 3, 2, 3), Shocks.STRONG, null)
                && !Shocks.near(t.getLevel(), Vec3.atCenterOf(at(t, 3, 2, 3)), 1.5, Shocks.STRONG, null), "oil takes none");
        t.startSequence().thenExecuteAfter(12, () -> t.assertTrue(!shocked(pig), "so it is safe")).thenSucceed();
    }

    @GameTest(maxTicks = 40)
    public void metalCarriesIt(GameTestHelper t) {
        for (int x = 0; x < 8; x++) {
            t.setBlock(x, 1, 1, Blocks.IRON_BLOCK);
            t.setBlock(x, 1, 6, x == 4 ? Blocks.STONE : Blocks.IRON_BLOCK);
        }
        LivingEntity on = Creatures.pig(t, new BlockPos(7, 2, 1));
        LivingEntity behindAGap = Creatures.pig(t, new BlockPos(7, 2, 6));
        Vec3 above = Vec3.atCenterOf(at(t, 0, 3, 1));
        // Straight down onto the end of the beam: it stops at its surface.
        t.assertTrue(Shocks.along(t.getLevel(), above, above.add(0, -1.5, 0), Shocks.WEAK, null), "a stroke that ends on it");
        t.assertTrue(Shocks.at(t.getLevel(), at(t, 0, 1, 6), Shocks.STRONG, null), "metal takes it");
        t.startSequence().thenExecuteAfter(9, () -> {
            t.assertTrue(shocked(on), "who stands on the other end of a beam feels it");
            t.assertTrue(!shocked(behindAGap), "but not over a gap");
        }).thenSucceed();
    }

    @GameTest(maxTicks = 60)
    public void aStunLetsGo(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        LivingEntity pig = Creatures.pig(t, new BlockPos(3, 1, 3));
        int[] held = {0};
        for (int i = 0; i < 43; i++) {
            t.runAfterDelay(i, () -> {
                Shocks.shock(level, pig, null);
                held[0] += Shocks.isStunned(pig) ? 1 : 0;
                pig.setHealth(pig.getMaxHealth());
            });
        }
        t.runAfterDelay(44, () -> {
            t.assertTrue(held[0] >= 12 && held[0] <= 15, "whoever keeps being shocked can still get away: held " + held[0] + " of 43");
            t.succeed();
        });
    }

    @GameTest(environment = "arcana_materials_gametest:crowded", maxTicks = 60)
    public void muchOfItStaysBounded(GameTestHelper t) {
        basin(t, water());
        Shocks shocks = Simulations.of(t.getLevel()).shocks();
        for (int i = 0; i < 30; i++) {
            t.runAfterDelay(i, () -> {
                for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 6, 2, 6)) {
                    Shocks.at(t.getLevel(), t.absolutePos(pos), Shocks.STRONG, null);
                }
                t.assertTrue(shocks.running() <= 24, "so many at a time: " + shocks.running());
                t.assertTrue(shocks.liveCells() <= 800 * 7, "and so many cells: " + shocks.liveCells());
            });
        }
        t.runAfterDelay(50, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 6, 2, 6)) {
                t.assertTrue(!shocks.isLive(t.absolutePos(pos)), "and then the water is safe again");
            }
            t.succeed();
        });
    }

    // ------------------------------------------------------------------ who starts it

    private static ServerPlayer join(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 5.0, 0.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    /** Fires a spell down into the near side of a basin; a pig stands on the far side. */
    private static void into(GameTestHelper t, SpellDef spell, Mods mods, boolean charges) {
        ServerPlayer player = join(t);
        basin(t, water());
        t.setBlock(3, 5, 0, Blocks.GLASS);
        LivingEntity pig = Creatures.pig(t, new BlockPos(5, 2, 6));
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(1.5, 5.0, 1.5)), new Vec3(0.0, -1.0, 0.0), spell, mods);
        t.runAfterDelay(12, () -> {
            t.getLevel().getServer().getPlayerList().remove(player);
            t.assertTrue(shocked(pig) == charges, spell.id() + (charges ? " charges the water" : " does nothing to the water")
                    + ", last hurt by " + pig.getLastDamageSource() + ", stunned " + Shocks.isStunned(pig));
            t.succeed();
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void aChargedBoltStartsIt(GameTestHelper t) {
        into(t, Spells.SPARK_BOLT, Mods.NONE.addCharge(1), true);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void aPlainSparkDoesNot(GameTestHelper t) {
        into(t, Spells.SPARK_BOLT, Mods.NONE, false);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void lightningStartsIt(GameTestHelper t) {
        into(t, Spells.THUNDER_STRIKE, Mods.NONE, true);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void aStormFieldStartsIt(GameTestHelper t) {
        into(t, Spells.STORM_FIELD, Mods.NONE, true);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 60)
    public void anEnemysLightningStartsIt(GameTestHelper t) {
        basin(t, water());
        LivingEntity adept = BestiaryEntities.of(EnemyType.STORM_ADEPT).create(t.getLevel(),
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        LivingEntity pig = Creatures.pig(t, new BlockPos(5, 2, 6));
        adept.setPos(t.absoluteVec(new Vec3(1.5, 7.0, 1.5)));
        Shots.launch(adept, EnemyShot.STORM_ORB, t.absoluteVec(new Vec3(1.5, 5.0, 1.5)), new Vec3(0.0, -0.6, 0.0));
        t.runAfterDelay(14, () -> {
            t.assertTrue(shocked(pig), "a ball of lightning charges the water");
            t.succeed();
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 60)
    public void aStormAdeptChargesWhatItStandsIn(GameTestHelper t) {
        basin(t, water());
        var adept = Creatures.still(t, BestiaryEntities.of(EnemyType.STORM_ADEPT), new Vec3(1.5, 2.0, 1.5));
        LivingEntity pig = Creatures.pig(t, new BlockPos(5, 2, 6));
        t.runAfterDelay(20, () -> {
            t.assertTrue(shocked(pig), "it charges the water it stands in");
            t.assertTrue(!shocked(adept) && !Shocks.isStunned(adept), "which does nothing to it");
            adept.discard();
            t.succeed();
        });
    }
}
