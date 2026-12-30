package dev.arcana.staves.gametest;

import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What modifiers make a projectile do in a real world ({@link Extra}); the numbers are in EngineSelfTest. */
public class ModifierGameTest {

    private static final Vec3 FROM = new Vec3(3.5, 3.0, 1.5);
    private static final Vec3 AHEAD = new Vec3(0.0, 0.0, 1.0);

    private static void cast(GameTestHelper t, ServerPlayer player, SpellDef spell, Mods mods) {
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, spell, mods);
    }

    private static Mods with(Extra extra) {
        return Mods.NONE.addExtra(extra);
    }

    private static float lost(Husk husk) {
        return husk.getMaxHealth() - husk.getHealth();
    }

    /** Most bolts in the air at once after casting this at a wall that nothing breaks, 3 blocks ahead. */
    private static void mostAtAWall(GameTestHelper t, Mods mods, int expected) {
        ServerPlayer player = SpellGameTest.join(t);
        for (int x = 0; x < 7; x++) {
            for (int y = 1; y < 7; y++) {
                t.setBlock(x, y, 5, Blocks.BEDROCK);
            }
        }
        cast(t, player, Spells.ARCANE_ORB, mods);
        int[] most = {0};
        for (int i = 1; i <= 12; i++) {
            t.runAfterDelay(i, () -> most[0] = Math.max(most[0], CastManager.countOf(player)));
        }
        t.runAfterDelay(13, () -> {
            t.assertValueEqual(most[0], expected, "bolts at once");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 30)
    public void aBounceMakesFourCopies(GameTestHelper t) {
        mostAtAWall(t, with(Extra.BOUNCE_COPIES).addBounces(1), 5);
    }

    @GameTest(maxTicks = 30)
    public void eightBombletsFallWhereItEnds(GameTestHelper t) {
        mostAtAWall(t, with(Extra.BOMBLETS), 8);
    }

    @GameTest(maxTicks = 30)
    public void eightCopiesBurstOutWhereItEnds(GameTestHelper t) {
        mostAtAWall(t, with(Extra.COPIES_AT_END), 8);
    }

    @GameTest(maxTicks = 40)
    public void aSlowBoltBurstsIntoAStar(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        cast(t, player, Spells.SPARK_BOLT, with(Extra.STAR).scaleSpeed(0.05));
        t.runAfterDelay(5, () -> {
            t.assertValueEqual(CastManager.countOf(player), 8, "darts");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aChainIsFiveBoltsOneAfterAnother(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        // A spark lives 20 ticks; this one 5, and the others their own time.
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CHAIN).addLifetime(-15).scaleSpeed(0.2));
        t.runAfterDelay(15, () -> {
            t.assertValueEqual(CastManager.countOf(player), 1, "bolts after the first has ended");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void stingingAirHurtsWhatItPasses(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.0, 2.0, 4.0));
        cast(t, player, Spells.ARCANE_ORB, with(Extra.STING).scaleSpeed(0.4));
        t.runAfterDelay(20, () -> {
            t.assertTrue(lost(husk) > 0.5f, "stung: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void devouringTakesInTheOthers(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        for (int i = 0; i < 2; i++) {
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(1.0 + 5 * i, 4.0, 1.0)), AHEAD, Spells.ARCANE_ORB,
                    Mods.NONE.scaleSpeed(0.02));
        }
        cast(t, player, Spells.SPARK_BOLT, with(Extra.DEVOUR));
        t.runAfterDelay(8, () -> {
            t.assertValueEqual(CastManager.countOf(player), 0, "bolts left");
            t.assertTrue(lost(husk) > 12.0f, "the spark does the damage of two orbs too: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void discsCircleUntilItEnds(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.1, 2.0, 1.6));
        cast(t, player, Spells.ARCANE_ORB, with(Extra.ORBIT_DISCS).scaleSpeed(0.02).addLifetime(-20));
        t.runAfterDelay(1, () -> t.assertValueEqual(CastManager.countOf(player), 5, "an orb and its discs"));
        t.runAfterDelay(20, () -> t.assertTrue(lost(husk) > 5.0f, "a disc hits what stands in its way: " + lost(husk)));
        t.runAfterDelay(34, () -> {
            t.assertValueEqual(CastManager.countOf(player), 0, "discs without their orb");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void sparksClingToAFoeAndSpareIt(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CLING_ZAPS));
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CLING_ZAPS));
        float[] after = {0};
        int[] most = {0};
        t.runAfterDelay(6, () -> after[0] = husk.getHealth());
        for (int i = 8; i < 40; i++) {
            t.runAfterDelay(i, () -> most[0] = Math.max(most[0], CastManager.countOf(player)));
        }
        t.runAfterDelay(41, () -> {
            t.assertTrue(most[0] >= 2 && most[0] <= 5, "one thrower and its sparks: " + most[0]);
            t.assertValueEqual(husk.getHealth(), after[0], "health of the one they cling to");
            husk.discard();
            t.runAfterDelay(12, () -> {
                t.assertValueEqual(CastManager.countOf(player), 0, "bolts once it is gone");
                SpellGameTest.leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void itJumpsToAFoeNearItsPath(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.8, 2.0, 5.0));
        cast(t, player, Spells.ARCANE_ORB, with(Extra.JUMP));
        t.runAfterDelay(12, () -> {
            t.assertTrue(lost(husk) > 5.0f, "hit: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void hitsOnBurningCreaturesAreCritical(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, Mods.NONE.addCritOn(Condition.BURNING));
        // The second one comes when the first hit no longer protects the husk.
        t.runAfterDelay(26, () -> {
            float plain = lost(husk);
            husk.setHealth(husk.getMaxHealth());
            husk.igniteForSeconds(5);
            cast(t, player, Spells.SPARK_BOLT, Mods.NONE.addCritOn(Condition.BURNING));
            t.runAfterDelay(6, () -> {
                t.assertTrue(plain > 1.0f && plain < 4.0f, "a plain hit: " + plain);
                t.assertTrue(lost(husk) > 3 * plain, "a critical one: " + lost(husk));
                SpellGameTest.leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 30)
    public void begoneSendsAwayAndKindlingBurns(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        for (int x = -14; x < 20; x++) {
            for (int z = -10; z < 20; z++) {
                t.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 4.5));
        Vec3 was = husk.position();
        cast(t, player, Spells.SPARK_BOLT, with(Extra.SEND_AWAY).addIgnite(4));
        t.runAfterDelay(8, () -> {
            t.assertTrue(husk.isOnFire(), "it burns");
            t.assertTrue(husk.position().distanceTo(was) > 1.0, "moved " + husk.position().distanceTo(was));
            husk.discard();
            SpellGameTest.leave(t, player);
        });
    }
}
