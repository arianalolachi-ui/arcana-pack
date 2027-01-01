package dev.arcana.materials.gametest;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The staves mod's modifiers that need materials: trails, changes, and criticals on stained creatures.
 * They run apart from the other tests, which their blasts would reach.
 */
public final class SpellMatterGameTests {

    private static final Vec3 AHEAD = new Vec3(0.0, 0.0, 1.0);

    private static ServerPlayer join(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2.0, 0.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private static void leave(GameTestHelper t, ServerPlayer player) {
        t.getLevel().getServer().getPlayerList().remove(player);
        t.succeed();
    }

    /** A trough of glass, 7 long, one block wide and deep, along the way of the bolts. */
    private static void trough(GameTestHelper t, Block in) {
        for (int z = 0; z < 7; z++) {
            for (int x = 2; x <= 4; x++) {
                t.setBlock(x, 1, z, Blocks.GLASS);
                t.setBlock(x, 2, z, x == 3 && z > 0 && z < 6 ? in : Blocks.GLASS);
            }
        }
    }

    private static int count(GameTestHelper t, String material) {
        Block block = ModBlocks.all().get(material);
        int n = 0;
        for (int x = 0; x < 7; x++) {
            for (int y = 1; y < 7; y++) {
                for (int z = 0; z < 7; z++) {
                    n += t.getBlockState(new BlockPos(x, y, z)).is(block) ? 1 : 0;
                }
            }
        }
        return n;
    }

    /** Sends a slow orb along the trough and looks what is there 20 ticks later. */
    private static void along(GameTestHelper t, Block in, Mods mods, Runnable check) {
        ServerPlayer player = join(t);
        trough(t, in);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 4.0, 1.5)), AHEAD, Spells.ARCANE_ORB,
                mods.scaleSpeed(0.3));
        t.runAfterDelay(20, () -> {
            check.run();
            leave(t, player);
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void aTrailOfWater(GameTestHelper t) {
        along(t, Blocks.AIR, Mods.NONE.addExtra(Extra.TRAIL_WATER),
                () -> t.assertTrue(count(t, "flowing_water") >= 2, "water: " + count(t, "flowing_water")));
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void waterTurnsToSludge(GameTestHelper t) {
        along(t, ModBlocks.all().get("flowing_water"), Mods.NONE.addExtra(Extra.WATER_TO_SLUDGE),
                () -> t.assertTrue(count(t, "blight_sludge") >= 3, "sludge: " + count(t, "blight_sludge")));
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void groundTurnsToSand(GameTestHelper t) {
        along(t, Blocks.STONE, Mods.NONE.addExtra(Extra.GROUND_TO_SAND),
                () -> t.assertTrue(count(t, "loose_sand") >= 3, "sand: " + count(t, "loose_sand")));
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void oilExplodes(GameTestHelper t) {
        along(t, ModBlocks.all().get("oil"), Mods.NONE.addExtra(Extra.LIQUID_TO_BLASTS),
                () -> t.assertTrue(count(t, "oil") <= 2, "oil left: " + count(t, "oil")));
    }

    /** What a spark with these modifiers does to a creature with this stain. */
    private static void onStained(GameTestHelper t, Stain stain, Mods mods, float least) {
        ServerPlayer player = join(t);
        t.setBlock(3, 1, 4, Blocks.STONE);
        LivingEntity husk = Creatures.still(t, EntityTypes.HUSK, new Vec3(3.5, 2.0, 4.5));
        StainEffects.splash(husk, stain, 1.0);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 1.5)), AHEAD, Spells.SPARK_BOLT, mods);
        t.runAfterDelay(8, () -> {
            float lost = husk.getMaxHealth() - husk.getHealth();
            t.assertTrue(lost >= least, "health lost: " + lost);
            leave(t, player);
        });
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void hitsOnTheWetAreCritical(GameTestHelper t) {
        onStained(t, Stain.SOAKED, Mods.NONE.addCritOn(Condition.WET), 9.0f);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void theOozyExplode(GameTestHelper t) {
        onStained(t, Stain.OOZY, Mods.NONE.addExtra(Extra.OOZE_BLAST), 8.0f);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void theTipsyExplode(GameTestHelper t) {
        onStained(t, Stain.TIPSY, Mods.NONE.addExtra(Extra.SPIRIT_BLAST), 8.0f);
    }

    @GameTest(environment = "arcana_materials_gametest:spells", maxTicks = 40)
    public void anOilTrailCoversWhatItHits(GameTestHelper t) {
        ServerPlayer player = join(t);
        t.setBlock(3, 1, 4, Blocks.STONE);
        LivingEntity husk = Creatures.still(t, EntityTypes.HUSK, new Vec3(3.5, 2.0, 4.5));
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 1.5)), AHEAD, Spells.SPARK_BOLT,
                Mods.NONE.addExtra(Extra.TRAIL_OIL));
        t.runAfterDelay(8, () -> {
            t.assertTrue(StainEffects.of(husk).has(Stain.OILY), "it is oily");
            leave(t, player);
        });
    }
}
