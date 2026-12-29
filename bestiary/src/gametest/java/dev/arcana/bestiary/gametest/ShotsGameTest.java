package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Enemy shots in a real world (combat/): {@code ./gradlew :bestiary:runLoadCheck}. */
public class ShotsGameTest {

    private static final Vec3 SHOOTER = new Vec3(1.5, 2, 3.5);
    private static final Vec3 TARGET = new Vec3(5.5, 2, 3.5);
    /** Which shots have hurt whom, for the test that asks. */
    private static final Set<String> HURT_BY = new HashSet<>();

    static {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (source instanceof EnemyDamage.FromShot from) {
                HURT_BY.add(entity.getUUID() + " " + from.shot());
            }
        });
    }

    @GameTest
    public void aPelletTakesSeven(GameTestHelper t) {
        room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, TARGET);
        Zombie shooter = shooter(t);
        fire(t, shooter, EnemyShot.PELLET, chest(player));
        fire(t, shooter, EnemyShot.PELLET, chest(player));
        t.runAfterDelay(8, () -> end(t, player, () -> {
            near(t, player.getHealth(), 86, "after two pellets at once");
            t.assertTrue(HURT_BY.contains(player.getUUID() + " PELLET"), "the damage says it was a pellet");
            near(t, shooter.getHealth(), shooter.getMaxHealth(), "the shooter's own health");
        }));
    }

    @GameTest(maxTicks = 60)
    public void aWallStopsAPellet(GameTestHelper t) {
        room(t, Blocks.BEDROCK);
        for (int y = 2; y <= 5; y++) {
            for (int z = 1; z <= 6; z++) {
                t.setBlock(new BlockPos(3, y, z), Blocks.STONE);
            }
        }
        ServerPlayer player = TestPlayers.join(t, TARGET);
        fire(t, shooter(t), EnemyShot.PELLET, chest(player));
        t.runAfterDelay(20, () -> end(t, player, () -> {
            near(t, player.getHealth(), 100, "behind a wall");
            t.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 3));
        }));
    }

    /** It rolls to the player's feet, waits for its fuse, then hurts, digs stone and leaves harder blocks alone. */
    @GameTest(maxTicks = 60)
    public void aBombWaitsForItsFuse(GameTestHelper t) {
        room(t, Blocks.STONE);
        t.setBlock(new BlockPos(5, 1, 2), Blocks.OBSIDIAN);
        ServerPlayer player = TestPlayers.join(t, TARGET);
        fire(t, shooter(t), EnemyShot.BOMB, player.position());
        int fuse = EnemyShot.BOMB.flight().lifeTicks();
        t.runAfterDelay(fuse - 4, () -> {
            if (player.getHealth() != 100) {
                TestPlayers.leave(t, player);
                t.fail("the bomb hurt before it went off");
            }
        });
        t.runAfterDelay(fuse + 4, () -> end(t, player, () -> {
            float taken = 100 - player.getHealth();
            t.assertTrue(taken > 4 && taken <= 18.01, "a bomb near the feet takes up to 18, took " + taken);
            int dug = 0;
            for (int x = 2; x <= 6; x++) {
                for (int z = 1; z <= 6; z++) {
                    dug += t.getBlockState(new BlockPos(x, 1, z)).isAir() ? 1 : 0;
                }
            }
            t.assertTrue(dug > 0, "it digs stone");
            t.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(5, 1, 2));
        }));
    }

    @GameTest
    public void aFireballBurstsAndBurns(GameTestHelper t) {
        room(t, Blocks.STONE);
        ServerPlayer player = TestPlayers.join(t, TARGET);
        Zombie shooter = shooter(t);
        shooter.snapTo(t.absoluteVec(new Vec3(4.2, 2, 3.5))); // close enough for its own blast to reach it
        Shots.fire(shooter, EnemyShot.FIREBALL, shooter.getEyePosition(), chest(player));
        t.runAfterDelay(4, () -> end(t, player, () -> {
            float taken = 100 - player.getHealth();
            t.assertTrue(taken > 19 && taken < 35, "a fireball takes about 21, and the flames a little more; took " + taken);
            t.assertTrue(shooter.getHealth() > shooter.getMaxHealth() - 3, "its own blast spares whoever threw it, only"
                    + " the flames don't: " + shooter.getHealth());
            t.assertBlockPresent(Blocks.STONE, new BlockPos(5, 1, 3));
        }));
    }

    @GameTest
    public void burningIsShort(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, TARGET);
        player.igniteForSeconds(8);
        end(t, player, () -> t.assertValueEqual(player.getRemainingFireTicks(), 40, "ticks on fire"));
    }

    /** In a batch of its own, because it leaves no room for anyone else's shots. */
    @GameTest(environment = "arcana_bestiary_gametest:alone", maxTicks = 60)
    public void neverMoreThanTheCap(GameTestHelper t) {
        Zombie shooter = shooter(t);
        Vec3 up = shooter.position().add(0, 200, 0);
        int fired = 0;
        while (fired <= Shots.MAX_SHOTS && Shots.fire(shooter, EnemyShot.PELLET, shooter.getEyePosition(), up)) {
            fired++;
        }
        t.assertTrue(fired <= Shots.MAX_SHOTS && Shots.count(t.getLevel()) == Shots.MAX_SHOTS, "in the air: "
                + Shots.count(t.getLevel()));
        t.runAfterDelay(EnemyShot.PELLET.flight().lifeTicks() + 3, () -> {
            t.assertTrue(Shots.count(t.getLevel()) < 20, "they are gone when their time is up");
            t.succeed();
        });
    }

    // helpers

    /** A closed box around the test, 7 blocks long inside, so nothing flies out. */
    private static void room(GameTestHelper t, Block floor) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                t.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
                t.setBlock(new BlockPos(x, 1, z), floor);
                for (int y = 2; y <= 6; y++) {
                    if (x == 0 || x == 7 || z == 0 || z == 7 || y == 6) {
                        t.setBlock(new BlockPos(x, y, z), Blocks.BEDROCK);
                    }
                }
            }
        }
    }

    private static Zombie shooter(GameTestHelper t) {
        Zombie shooter = t.spawnWithNoFreeWill(TestEnemy.TYPE, SHOOTER);
        shooter.setPersistenceRequired();
        return shooter;
    }

    private static Vec3 chest(LivingEntity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private static void fire(GameTestHelper t, Zombie shooter, EnemyShot kind, Vec3 at) {
        t.assertTrue(Shots.fire(shooter, kind, shooter.getEyePosition(), at), "fired");
    }

    private static void end(GameTestHelper t, ServerPlayer player, Runnable checks) {
        try {
            checks.run();
        } finally {
            TestPlayers.leave(t, player);
        }
        t.succeed();
    }

    private static void near(GameTestHelper t, double got, double expected, String what) {
        t.assertTrue(Math.abs(got - expected) < 0.01, what + ": expected " + expected + ", got " + got);
    }
}
