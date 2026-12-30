package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.BossMind;
import dev.arcana.bestiary.engine.BossRules;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The Deepwright in a real world. Each fight has the world to itself: no wall holds its orbs, and it goes for the nearest
 * player whoever's test that is.
 */
public class BossGameTest {

    private static final String ALONE = "arcana_bestiary_gametest:boss";
    private static final String ALONE_2 = "arcana_bestiary_gametest:boss_2";
    private static final String ALONE_3 = "arcana_bestiary_gametest:boss_3";
    private static final String ALONE_4 = "arcana_bestiary_gametest:boss_4";
    private static final String ALONE_5 = "arcana_bestiary_gametest:boss_5";
    private static final String ALONE_6 = "arcana_bestiary_gametest:boss_6";
    private static final Vec3 HOME = new Vec3(3.5, 12, 3.5);

    private static final List<Vec3> DEFEATED = new ArrayList<>();

    static {
        BossFight.DEFEATED.register((level, boss, home) -> DEFEATED.add(home));
    }

    /** Until someone takes what it works on, nothing hurts it and it hurts nobody. Then it stands what the rules say. */
    @GameTest(maxTicks = 80, environment = ALONE)
    public void itMindsNobodyUntilItIsWoken(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(HOME), 0);
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 2, 3.5));
        double full = BossRules.health(0);
        t.runAfterDelay(30, () -> {
            boss.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 50);
            guarded(t, player, () -> {
                ShotsGameTest.near(t, (float) boss.health(), full, "asleep");
                ShotsGameTest.near(t, player.getHealth(), 100, "and harmless");
                t.assertTrue(boss.getBoundingBox().getCenter().distanceTo(t.absoluteVec(HOME)) < 0.1, "it stays where it hangs");
                t.assertTrue(BossFight.wake(t.getLevel(), player.position()), "there is one to wake");
                t.assertTrue(!BossFight.wake(t.getLevel(), player.position()), "but only once");
            });
            boss.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 10);
            guarded(t, player, () -> ShotsGameTest.near(t, (float) boss.health(), full - 20, "a blow counts double"));
            boss.hurtServer(t.getLevel(), EnemyDamage.hit(t.getLevel(), player, EnemyShot.PELLET), 10);
            boss.discard();
            ShotsGameTest.end(t, player, () -> ShotsGameTest.near(t, (float) boss.health(), full - 23, "a shot hardly at all"));
        });
    }

    /** All by itself it finds a player who stands about, and hurts them. */
    @GameTest(maxTicks = 700, environment = ALONE_2)
    public void itFights(GameTestHelper t) {
        floor(t);
        Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(HOME), 0);
        ServerPlayer player = TestPlayers.join(t, new Vec3(0.5, 2, 0.5));
        boss.wake();
        t.onEachTick(() -> {
            if (player.getHealth() < 100) {
                boss.discard();
                ShotsGameTest.end(t, player, () -> t.assertTrue(player.getHealth() > 40, "not all at once: " + player.getHealth()));
            }
        });
    }

    /** Its blow: seen coming, and terrible even at some distance. */
    @GameTest(maxTicks = 120, environment = ALONE_3)
    public void itsBlowComesLate(GameTestHelper t) {
        floor(t);
        Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(new Vec3(3.5, 4, 3.5)), 0);
        ServerPlayer near = TestPlayers.join(t, new Vec3(1.5, 2, 3.5));
        boss.wake();
        boss.mind().insist(BossMind.Phase.SLAM);
        List<Vec3> blow = new ArrayList<>();
        List<Integer> began = new ArrayList<>();
        t.onEachTick(() -> {
            if (blow.isEmpty()) {
                Shots.near(t.getLevel(), boss.position(), 8).stream().filter(s -> s.kind() == EnemyShot.SLAM).forEach(s -> {
                    blow.add(s.pos());
                    began.add(boss.tickCount);
                });
            } else if (near.getHealth() < 100) {
                int took = boss.tickCount - began.getFirst();
                boss.discard();
                ShotsGameTest.end(t, near, () -> {
                    t.assertTrue(took >= 20 && took <= 30, "it leaves time to get away: " + took);
                    t.assertTrue(near.getHealth() < 60, "even at arm's length it hurts badly: " + near.getHealth());
                });
            }
        });
    }

    /** What would kill it only begins its end. Then it says so, once, and is gone. */
    @GameTest(maxTicks = 100, environment = ALONE_4)
    public void itComesApart(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 2, 3.5));
        t.onEachTick(() -> player.setHealth(100)); // still someone to go for, unlike in Creative
        Vec3 home = t.absoluteVec(HOME);
        Deepwright boss = BossFight.place(t.getLevel(), home, 0);
        boss.wake();
        boss.setHealth(10);
        boss.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 500);
        Predicate<Vec3> here = at -> at.distanceTo(home) < 0.01;
        guarded(t, player, () -> t.assertTrue(boss.isAlive() && boss.isDying(), "not dead yet"));
        t.runAfterDelay(30, () -> guarded(t, player, () -> t.assertTrue(!boss.isRemoved() && DEFEATED.stream().noneMatch(here), "still at it")));
        t.runAfterDelay(50, () -> ShotsGameTest.end(t, player, () -> {
            t.assertTrue(boss.isRemoved(), "gone");
            t.assertValueEqual(DEFEATED.stream().filter(here).count(), 1L, "how often it was said");
        }));
    }

    /** Behind its shield no shot gets through, until it has stopped as many as it can. */
    @GameTest(maxTicks = 200, environment = ALONE_5)
    public void itsShieldStopsShotsAndBursts(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 2, 3.5));
        t.onEachTick(() -> player.setHealth(100)); // still someone to go for, unlike in Creative
        Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(HOME), 0);
        boss.wake();
        boss.mind().insist(BossMind.Phase.RINGS);
        int[] fired = {0};
        t.onEachTick(() -> {
            Vec3 at = boss.getBoundingBox().getCenter();
            if (fired[0] == 0 && boss.isShielded() || fired[0] > 0 && fired[0] < 40 && boss.isShielded()) {
                Shots.fire(player, EnemyShot.PELLET, at.add(0, -6, 0), at);
                fired[0]++;
            } else if (fired[0] > 0) {
                float health = (float) boss.health();
                boss.discard();
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(fired[0] >= BossRules.SHIELD_SHOTS && fired[0] < 40, "it bursts after a dozen: " + fired[0]);
                    ShotsGameTest.near(t, health, BossRules.health(0), "nothing got through");
                });
            }
        });
    }

    /** Lava around it goes, and a helper comes. */
    @GameTest(maxTicks = 80, environment = ALONE_6)
    public void itClearsUpAndCallsHelp(GameTestHelper t) {
        floor(t);
        BlockPos lava = new BlockPos(2, 2, 2);
        t.setBlock(lava, Blocks.LAVA);
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 2, 5.5));
        t.onEachTick(() -> player.setHealth(100)); // still someone to go for, unlike in Creative
        Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(HOME), 0);
        boss.wake();
        boss.mind().insist(BossMind.Phase.CLEANSE);
        t.runAfterDelay(46, () -> {
            guarded(t, player, () -> t.assertBlockPresent(Blocks.AIR, lava));
            boss.mind().insist(BossMind.Phase.HELPER);
        });
        t.runAfterDelay(78, () -> {
            List<ArcanaEnemy> helpers = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, boss.getBoundingBox().inflate(30),
                    e -> e.kind() == EnemyType.WRIGHTLING);
            boss.discard();
            helpers.forEach(ArcanaEnemy::discard);
            ShotsGameTest.end(t, player, () -> t.assertValueEqual(helpers.size(), 1, "helpers"));
        });
    }

    @GameTest(maxTicks = 80)
    public void noWallStopsAnOrb(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        for (int y = 2; y <= 5; y++) {
            for (int z = 1; z <= 6; z++) {
                t.setBlock(new BlockPos(3, y, z), Blocks.BEDROCK);
            }
        }
        ServerPlayer player = TestPlayers.join(t, new Vec3(5.5, 2, 3.5));
        ArcanaEnemy shooter = helper(t, new Vec3(1.5, 2.5, 3.5));
        shooter.setNoAi(true);
        Shots.fire(shooter, EnemyShot.ORB, shooter.getEyePosition(), player.getBoundingBox().getCenter());
        t.runAfterDelay(30, () -> ShotsGameTest.end(t, player,
                () -> ShotsGameTest.near(t, player.getHealth(), 100 - EnemyShot.ORB.hit().damage(), "behind bedrock")));
    }

    /** A lump of fire comes down, burns there, and two more go up. */
    @GameTest(maxTicks = 80)
    public void fireSplits(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy shooter = helper(t, new Vec3(1.5, 2.5, 1.5));
        shooter.setNoAi(true);
        Shots.launch(shooter, EnemyShot.EMBERFALL, t.absoluteVec(new Vec3(3.5, 3.5, 3.5)), Vec3.ZERO);
        int[] most = {0};
        t.onEachTick(() -> most[0] = Math.max(most[0], (int) Shots.near(t.getLevel(), t.absoluteVec(new Vec3(3.5, 3, 3.5)), 4)
                .stream().filter(s -> s.kind() == EnemyShot.SPOUT).count()));
        t.runAfterDelay(60, () -> {
            t.assertValueEqual(most[0], 2, "spouts");
            int fires = 0;
            for (BlockPos p : BlockPos.betweenClosed(1, 2, 1, 6, 4, 6)) {
                fires += t.getBlockState(p).is(Blocks.FIRE) ? 1 : 0;
            }
            t.assertTrue(fires > 0, "it burns");
            t.succeed();
        });
    }

    /** It hurts up close, over and over, and carries no gold. */
    @GameTest(maxTicks = 200)
    public void aWrightlingWeldsAndIsPoor(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, new Vec3(5.5, 2, 3.5));
        ArcanaEnemy helper = helper(t, new Vec3(1.5, 2.5, 3.5));
        boolean[] dead = {false};
        t.onEachTick(() -> {
            if (!dead[0] && player.getHealth() <= 80) {
                dead[0] = true;
                helper.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 10_000);
                t.runAfterDelay(25, () -> ShotsGameTest.end(t, player, () -> t.assertTrue(t.getLevel().getEntitiesOfClass(GoldNugget.class,
                        new AABB(t.absolutePos(new BlockPos(3, 3, 3))).inflate(5)).isEmpty(), "no gold")));
            }
        });
    }

    private static ArcanaEnemy helper(GameTestHelper t, Vec3 where) {
        ArcanaEnemy enemy = BestiaryEntities.of(EnemyType.WRIGHTLING).create(t.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = t.absoluteVec(where);
        enemy.snapTo(at.x, at.y, at.z, 0, 0);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }

    private static void floor(GameTestHelper t) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                t.setBlock(new BlockPos(x, 1, z), Blocks.BEDROCK);
            }
        }
    }

    /** Checks that must not leave a player behind when they fail. */
    private static void guarded(GameTestHelper t, ServerPlayer player, Runnable checks) {
        try {
            checks.run();
        } catch (RuntimeException e) {
            TestPlayers.leave(t, player);
            throw e;
        }
    }
}
