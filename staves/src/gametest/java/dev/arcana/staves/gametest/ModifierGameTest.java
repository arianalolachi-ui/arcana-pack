package dev.arcana.staves.gametest;

import dev.arcana.staves.engine.Path;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Curse;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.rules.GodMessages;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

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

    /**
     * Straight up from far above the other tests, also above the one that turns every bolt. Walls would use the chain up
     * at once, and it would hit the other tests' creatures.
     */
    @GameTest(maxTicks = 120)
    public void aChainIsFiveBoltsOneAfterAnother(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        // A spark lives 20 ticks; this one 5, and the four others their own time: 85 in all.
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 205.0, 3.5)), new Vec3(0.0, 1.0, 0.0), Spells.SPARK_BOLT,
                with(Extra.CHAIN).addLifetime(-15).scaleSpeed(0.2));
        for (int i = 1; i < 78; i++) {
            int tick = i;
            t.runAfterDelay(i, () -> t.assertValueEqual(CastManager.countOf(player), 1, "bolts at tick " + tick));
        }
        t.runAfterDelay(95, () -> {
            t.assertValueEqual(CastManager.countOf(player), 0, "bolts after the fifth");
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

    /** High above the others, whose creatures would draw it too. */
    @GameTest(maxTicks = 40)
    public void aLodestoneShotTurnsBackToAFoeBehindIt(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 250.0, 1.5));
        husk.setNoGravity(true);
        CastManager.fireFrom(player, husk.getBoundingBox().getCenter().add(0.0, 0.0, 3.0), AHEAD, Spells.SPARK_BOLT,
                Mods.NONE.addPath(Path.PULLED).scaleSpeed(0.5));
        t.runAfterDelay(20, () -> {
            t.assertTrue(lost(husk) > 2.0f, "hit from behind: " + lost(husk));
            husk.discard();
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
            t.assertTrue(husk.getHealth() == after[0], "the one they cling to had " + after[0] + " and has "
                    + husk.getHealth() + ", last hurt by " + husk.getLastDamageSource());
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

    @GameTest(maxTicks = 40)
    public void everyBoltOfAShotDoesItsFullDamage(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        for (int i = 0; i < 3; i++) {
            cast(t, player, Spells.SPARK_BOLT, Mods.NONE);
        }
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) > 7.0f, "three sparks at once: " + lost(husk));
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

    /** On a floor far above the other tests: it may end up a dozen blocks away, in their water or in their way. */
    @GameTest(maxTicks = 30)
    public void begoneSendsAwayAndKindlingBurns(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-11, 101, -10), new BlockPos(18, 101, 19))) {
            t.setBlock(p, Blocks.STONE);
        }
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 102.0, 4.5));
        Vec3 was = husk.position();
        CastManager.fireFrom(player, t.absoluteVec(FROM.add(0.0, 100.0, 0.0)), AHEAD, Spells.SPARK_BOLT,
                with(Extra.SEND_AWAY).addIgnite(4));
        t.runAfterDelay(8, () -> {
            t.assertTrue(husk.isOnFire(), "it burns");
            t.assertTrue(husk.position().distanceTo(was) > 1.0, "moved " + husk.position().distanceTo(was));
            husk.discard();
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aWastingCurseEatsAwayAndAddsUp(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, Mods.NONE.addCurse(Curse.WASTING).addCurse(Curse.WASTING));
        float[] after = {0};
        t.runAfterDelay(5, () -> after[0] = lost(husk));
        t.runAfterDelay(26, () -> {
            float more = lost(husk) - after[0];
            t.assertTrue(more >= 5.5f && more <= 9.5f, "two curses take 3 twice a second: " + more);
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aCurseMakesTheNextBoltHurtMore(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, Mods.NONE.addCurse(Curse.BOLTS));
        t.runAfterDelay(6, () -> {
            float plain = lost(husk);
            cast(t, player, Spells.SPARK_BOLT, Mods.NONE);
            t.runAfterDelay(6, () -> {
                float second = lost(husk) - plain;
                t.assertTrue(second > plain * 1.2f && second < plain * 1.3f, plain + ", then " + second);
                SpellGameTest.leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void onlyTheWeakTurnToStone(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, with(Extra.PETRIFY));
        t.runAfterDelay(6, () -> {
            t.assertTrue(husk.isAlive(), "a healthy one lives");
            husk.setHealth(10.0f);
            cast(t, player, Spells.SPARK_BOLT, with(Extra.PETRIFY));
            t.runAfterDelay(6, () -> {
                t.assertTrue(!husk.isAlive(), "a weak one doesn't: " + husk.getHealth());
                SpellGameTest.leave(t, player);
            });
        });
    }

    /** Runs apart from the others: it would turn their bolts too. */
    @GameTest(maxTicks = 40, environment = "arcana_staves_gametest:alone")
    public void everyProjectileBecomesASaw(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, Mods.NONE.scaleSpeed(0.5));
        t.runAfterDelay(1, () -> cast(t, player, Spells.TURN_SAWS, Mods.NONE));
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) > 10.0f, "a saw's damage, not a spark's 3: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aSpellCastFarAwayStartsAtItsCaster(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        // From behind the husk and away from it: only from the caster does it hit.
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 6.5)), AHEAD, Spells.SPARK_BOLT,
                Mods.NONE.withFromCaster());
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) > 1.0f, "hit: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 90)
    public void flamesClingToAFoeAndSpareIt(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CLING_FIRE));
        float[] after = {0};
        t.runAfterDelay(6, () -> after[0] = husk.getHealth());
        t.runAfterDelay(80, () -> {
            t.assertTrue(husk.getHealth() == after[0], "the one they cling to had " + after[0] + " and has "
                    + husk.getHealth() + ", last hurt by " + husk.getLastDamageSource());
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void lightningRunsBetweenTwoProjectiles(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 3.5));
        // One on either side of the husk; neither touches it.
        for (double x : new double[] {1.5, 5.5}) {
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(x, 3.0, 2.5)), AHEAD, Spells.ARCANE_ORB,
                    with(Extra.LINE_SPARKS).scaleSpeed(0.15));
        }
        t.runAfterDelay(25, () -> {
            t.assertTrue(lost(husk) >= 3.0f, "struck in passing: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aChargeLeapsToTheNextOne(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        Husk beside = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.5, 2.0, 4.5));
        cast(t, player, Spells.SPARK_BOLT, Mods.NONE.addCharge(1));
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) > 4.0f, "a spark and a charge: " + lost(husk));
            t.assertTrue(lost(beside) > 2.0f, "the one beside it: " + lost(beside));
            SpellGameTest.leave(t, player);
        });
    }

    /** Runs apart from the others: it counts every foe around. */
    @GameTest(maxTicks = 40, environment = "arcana_staves_gametest:alone")
    public void aCrowdGivesPower(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        for (double x : new double[] {1.0, 6.0}) {
            t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(x, 2.0, 4.5));
        }
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CROWD_POWER));
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) >= 6.0f, "a spark and a sixteenth of 60 health: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aRayAtEachBounce(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        for (int x = 0; x < 7; x++) {
            for (int y = 2; y < 6; y++) {
                t.setBlock(x, y, 6, Blocks.BEDROCK);
            }
        }
        // It passes over the husk; only the ray comes back down to it.
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 2.0));
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 4.0)), AHEAD, Spells.SPARK_BOLT,
                with(Extra.BOUNCE_RAY).addBounces(1));
        t.runAfterDelay(8, () -> {
            t.assertTrue(lost(husk) > 10.0f, "the ray's 12 and more: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aShieldTurnsAwayTheOtherSidesBolts(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Husk archer = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 6.0));
        cast(t, player, Spells.ARCANE_ORB, with(Extra.SHIELD).scaleSpeed(0.05));
        ItemStack staff = new ItemStack(ModItems.staff(StaffTier.CELESTIAL));
        staff.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(List.of("spark_bolt")));
        float health = player.getHealth();
        t.runAfterDelay(2, () -> t.assertTrue(CastManager.tryFire(archer, staff, t.absoluteVec(new Vec3(3.5, 3.0, 5.4)),
                t.absoluteVec(new Vec3(3.5, 3.0, 0.5))), "it fires"));
        t.runAfterDelay(14, () -> {
            t.assertValueEqual(player.getHealth(), health, "health of the one behind the shield");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aLampGoesAlongAndGoesOut(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        cast(t, player, Spells.ARCANE_ORB, with(Extra.LIGHT).scaleSpeed(0.1).addLifetime(-38));
        t.runAfterDelay(3, () -> t.assertValueEqual(lamps(t), 1, "lamps while it flies"));
        t.runAfterDelay(6, () -> t.assertValueEqual(lamps(t), 1, "lamps a little later"));
        t.startSequence().thenIdle(7).thenWaitUntil(() -> t.assertValueEqual(lamps(t), 0, "lamps once it has ended"))
                .thenExecute(() -> SpellGameTest.leave(t, player));
    }

    private static int lamps(GameTestHelper t) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            n += t.getBlockState(pos).is(Blocks.LIGHT) ? 1 : 0;
        }
        return n;
    }

    @GameTest(maxTicks = 40)
    public void aBoltFindsTheStaffThatLiesAbout(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Vec3 lies = t.absoluteVec(new Vec3(6.0, 2.2, 3.0));
        ItemEntity item = new ItemEntity(t.getLevel(), lies.x, lies.y, lies.z, staff("spark_bolt"), 0.0, 0.0, 0.0);
        item.setPickUpDelay(200);
        t.getLevel().addFreshEntity(item);
        cast(t, player, Spells.ARCANE_ORB, Mods.NONE.addPath(Path.SEEK_STAFF).scaleSpeed(0.4));
        double[] nearest = {99.0};
        t.onEachTick(() -> CastManager.near(player, lies, 8.0)
                .forEach(b -> nearest[0] = Math.min(nearest[0], b.pos().distanceTo(item.position()))));
        t.runAfterDelay(20, () -> {
            t.assertTrue(nearest[0] < 1.0, "it got as near as " + nearest[0]);
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aWardTurnsShotsWhileTheStaffIsHeld(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff("ward", "torch"));
        Husk archer = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 6.0));
        float health = player.getHealth();
        for (int i = 0; i < 2; i++) {
            t.runAfterDelay(2 + 8 * i, () -> t.assertTrue(CastManager.tryFire(archer, staff("spark_bolt"),
                    t.absoluteVec(new Vec3(3.5, 3.0, 5.4)), player.getBoundingBox().getCenter()), "it fires"));
        }
        t.runAfterDelay(8, () -> t.assertValueEqual(lamps(t), 1, "lamps: the staff's"));
        t.runAfterDelay(22, () -> {
            t.assertValueEqual(player.getHealth(), health, "health of who holds the ward");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        t.runAfterDelay(25, () -> {
            t.assertValueEqual(lamps(t), 0, "lamps without the staff");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aWispShootsByItself(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff("wisp"));
        t.succeedWhen(() -> {
            t.assertTrue(lost(husk) >= 4.0f, "two shots or more: " + lost(husk));
            t.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    private static ItemStack staff(String... spells) {
        ItemStack staff = new ItemStack(ModItems.staff(StaffTier.CELESTIAL));
        staff.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(List.of(spells)));
        return staff;
    }

    @GameTest(maxTicks = 40)
    public void nobodyIsHurtWhoIsNowhere(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        cast(t, player, Spells.NOWHERE, Mods.NONE);
        float health = player.getHealth();
        t.runAfterDelay(4, () -> {
            player.hurtServer(t.getLevel(), t.getLevel().damageSources().generic(), 4.0f);
            t.assertTrue(player.isInvisible() && player.getHealth() == health, "gone, with " + player.getHealth());
        });
        t.runAfterDelay(12, () -> {
            player.hurtServer(t.getLevel(), t.getLevel().damageSources().generic(), 4.0f);
            t.assertTrue(!player.isInvisible() && player.getHealth() < health, "back, with " + player.getHealth());
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aShotThatLastsExactlyMinusOneNeverEnds(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        int all = Spells.VINE_GATE.bolt().lifetimeTicks();
        cast(t, player, Spells.VINE_GATE, Mods.NONE.addLifetime(-all - 1));
        t.assertTrue(GodMessages.IMPRESSED.wasSaid(), "the gods are impressed");
        cast(t, player, Spells.VINE_GATE, Mods.NONE.addLifetime(-all - 2));
        t.runAfterDelay(1, () -> t.assertTrue(CastManager.countOf(player) >= 1, "it is there"));
        t.runAfterDelay(50, () -> {
            t.assertTrue(CastManager.countOf(player) >= 1, "and still is");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 450)
    public void whoeverIsNowhereForLongIsMissed(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        SpellGameTest.floor(t);
        Vec3 at = player.position();
        cast(t, player, Spells.NOWHERE, Mods.NONE.addLifetime(-14));
        t.runAfterDelay(90, () -> {
            t.assertTrue(!GodMessages.CANNOT_FIND.wasSaid(), "not yet");
            player.setDeltaMovement(0.0, 1.0, 1.0);
            player.snapTo(at.x, at.y + 3.0, at.z);
        });
        t.runAfterDelay(110, () -> {
            t.assertTrue(GodMessages.CANNOT_FIND.wasSaid() && !GodMessages.LOOKING.wasSaid(), "they cannot find the player");
            t.assertTrue(player.position().distanceTo(at) < 0.2, "who can't move");
            player.setItemInHand(InteractionHand.MAIN_HAND, staff("spark_bolt"));
            t.assertTrue(!CastManager.tryFire(player, player.getMainHandItem()), "or cast");
        });
        t.runAfterDelay(210, () -> t.assertTrue(GodMessages.LOOKING.wasSaid(), "they look"));
        t.runAfterDelay(390, () -> t.assertTrue(player.isInvisible(), "no way back"));
        t.runAfterDelay(420, () -> {
            t.assertTrue(!player.isInvisible() && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "given up");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest(maxTicks = 20)
    public void aHugeHitFrightensTheGods(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        player.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 0.0f);
        husk.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1_000_000.0f);
        t.assertTrue(!GodMessages.AFRAID.wasSaid(), "a million is not more than a million");
        SpellGameTest.target(t).hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1_000_001.0f);
        t.assertTrue(GodMessages.AFRAID.wasSaid(), "the gods are afraid");
        SpellGameTest.leave(t, player);
    }

    @GameTest(maxTicks = 50)
    public void crackersGoOffWhereItEnds(GameTestHelper t) {
        ServerPlayer player = SpellGameTest.join(t);
        Husk husk = SpellGameTest.target(t);
        cast(t, player, Spells.SPARK_BOLT, with(Extra.CRACKERS));
        t.runAfterDelay(30, () -> {
            // The spark alone does 3; the blasts scatter, so how much they add is chance.
            t.assertTrue(lost(husk) > 3.5f, "a spark and some blasts: " + lost(husk));
            SpellGameTest.leave(t, player);
        });
    }
}
