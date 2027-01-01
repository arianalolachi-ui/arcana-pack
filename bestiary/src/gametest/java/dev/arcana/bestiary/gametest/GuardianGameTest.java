package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.api.Guardians;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The guardians of the rest rooms in a real world, each test with the world to itself, high above the box that holds it. */
public class GuardianGameTest {

    private static final Vec3 HERE = new Vec3(3.5, 14, 3.5);

    private record Fallen(ArcanaEnemy guardian, boolean enraged) {
    }

    private static final List<Fallen> DEFEATED = new ArrayList<>();

    static {
        Guardians.DEFEATED.register((level, guardian, enraged, at) -> DEFEATED.add(new Fallen(guardian, enraged)));
    }

    /** First only light, which nothing hurts; then it is there and goes for whoever is near. */
    @GameTest(maxTicks = 300, environment = "arcana_bestiary_gametest:guardian_1", skyAccess = true)
    public void itArrivesAndFights(GameTestHelper t) {
        platform(t);
        ServerPlayer player = TestPlayers.join(t, new Vec3(0.5, 12, 0.5));
        ArcanaEnemy keeper = Guardians.send(t.getLevel(), t.absoluteVec(HERE), false);
        boolean[] was = new boolean[2];
        t.runAfterDelay(40, () -> {
            was[0] = keeper.isArriving() && keeper.isInvisible()
                    && !keeper.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 10) && player.getHealth() == 100;
        });
        t.runAfterDelay(66, () -> was[1] = !keeper.isArriving() && !keeper.isInvisible() && keeper.getHealth() == 600);
        t.onEachTick(() -> {
            if (t.getTick() > 66 && player.getHealth() < 100) {
                Guardians.clear(t.getLevel());
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(was[0], "only light at first");
                    t.assertTrue(was[1], "then there, and whole");
                });
            }
        });
    }

    /** One shot from outside never gets through. Many in a row do, and so does one from inside. */
    @GameTest(maxTicks = 200, environment = "arcana_bestiary_gametest:guardian_2", skyAccess = true)
    public void itsShieldStopsSingleShots(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 2, 3.5));
        player.setGameMode(GameType.CREATIVE); // it minds nobody
        ArcanaEnemy keeper = Guardians.send(t.getLevel(), t.absoluteVec(HERE), false);
        float[] health = new float[3];
        t.runAfterDelay(115, () -> shoot(player, keeper, 6));
        t.runAfterDelay(130, () -> {
            health[0] = keeper.getHealth();
            shoot(player, keeper, 2.2);
        });
        t.runAfterDelay(140, () -> health[1] = keeper.getHealth());
        for (int i = 0; i < 10; i++) {
            t.runAfterDelay(141 + i, () -> shoot(player, keeper, 6));
        }
        t.runAfterDelay(165, () -> {
            health[2] = keeper.getHealth();
            Guardians.clear(t.getLevel());
            ShotsGameTest.end(t, player, () -> {
                t.assertTrue(health[0] == 600, "one is stopped: " + health[0]);
                t.assertTrue(health[1] < 600, "from inside it hits: " + health[1]);
                t.assertTrue(health[2] < health[1], "many get through: " + health[2]);
            });
        });
    }

    /** The stronger one, once it has seen someone, comes through obsidian and leaves a hole. */
    @GameTest(maxTicks = 300, environment = "arcana_bestiary_gametest:guardian_3", skyAccess = true)
    public void theWrothOneComesThroughWalls(GameTestHelper t) {
        for (int y = 10; y <= 18; y++) {
            for (int z = -1; z <= 8; z++) {
                t.setBlock(new BlockPos(7, y, z), y == 18 ? Blocks.BEDROCK : Blocks.OBSIDIAN);
            }
        }
        ServerPlayer player = TestPlayers.join(t, new Vec3(3.5, 12, 0.5));
        ArcanaEnemy wroth = Guardians.send(t.getLevel(), t.absoluteVec(new Vec3(1.5, 14, 3.5)), true);
        boolean[] away = {false};
        t.onEachTick(() -> {
            player.setHealth(100);
            // By its own clock, which may start late: it has been there long enough to see them.
            if (!away[0] && wroth.tickCount >= 80) {
                away[0] = true;
                Vec3 off = t.absoluteVec(new Vec3(33.5, 14, 3.5));
                player.teleportTo(off.x, off.y, off.z);
            }
            // No further than the wall: the chunk behind it may not be loaded.
            // Any block of its way: each is spared by chance, now and then until it is past.
            if (away[0] && BlockPos.betweenClosedStream(7, 12, 2, 7, 15, 5).anyMatch(p -> t.getBlockState(p).isAir()) && wroth.getX() > t.absoluteVec(new Vec3(5, 0, 0)).x) {
                Guardians.clear(t.getLevel());
                ShotsGameTest.end(t, player, () -> t.assertBlockPresent(Blocks.BEDROCK, new BlockPos(7, 18, 3)));
            }
        });
    }

    /** Its orb ends in a ring of splinters; and its end is told once and pays. */
    @GameTest(maxTicks = 100, environment = "arcana_bestiary_gametest:guardian_4", skyAccess = true)
    public void orbsSplitAndDeathPays(GameTestHelper t) {
        platform(t);
        ArcanaEnemy wroth = Guardians.send(t.getLevel(), t.absoluteVec(HERE), true);
        ArcanaEnemy keeper = Guardians.send(t.getLevel(), t.absoluteVec(HERE), false);
        t.runAfterDelay(65, () -> {
            Shots.burst(t.getLevel(), wroth, EnemyShot.WRATH, t.absoluteVec(HERE));
            long splinters = Shots.near(t.getLevel(), t.absoluteVec(HERE), 3).stream().filter(s -> s.kind() == EnemyShot.WROTH_SPLINTER).count();
            for (ArcanaEnemy one : List.of(wroth, keeper)) {
                one.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 100_000);
            }
            int gold = t.getLevel().getEntitiesOfClass(GoldNugget.class, new AABB(t.absolutePos(new BlockPos(3, 14, 3))).inflate(6)).stream()
                    .mapToInt(GoldNugget::amount).sum();
            Guardians.clear(t.getLevel());
            t.assertValueEqual(splinters, 12L, "splinters");
            t.assertValueEqual(DEFEATED.stream().filter(f -> f.guardian == wroth && f.enraged).count(), 1L, "the wroth one's end");
            t.assertValueEqual(DEFEATED.stream().filter(f -> f.guardian == keeper && !f.enraged).count(), 1L, "the other's end");
            t.assertValueEqual(gold, 600, "gold of both");
            t.succeed();
        });
    }

    /** Saved while it arrives, it still arrives; and pacified it leaves players alone. */
    @GameTest(maxTicks = 200, environment = "arcana_bestiary_gametest:guardian_5", skyAccess = true)
    public void itIsSavedAndPacified(GameTestHelper t) {
        platform(t);
        ArcanaEnemy keeper = Guardians.send(t.getLevel(), t.absoluteVec(HERE), true);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, t.getLevel().registryAccess());
        keeper.saveWithoutId(saved);
        ArcanaEnemy again = BestiaryEntities.of(keeper.kind()).create(t.getLevel(), EntitySpawnReason.LOAD);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, t.getLevel().registryAccess(), saved.buildResult()));
        t.assertTrue(again.isArriving() && again.isInvisible(), "still on its way");
        t.assertValueEqual(Guardians.pacify(t.getLevel()), 1, "pacified");
        ServerPlayer player = TestPlayers.join(t, new Vec3(0.5, 12, 0.5));
        t.runAfterDelay(150, () -> {
            boolean calm = keeper.getTarget() == null && keeper.isFriend();
            Guardians.clear(t.getLevel());
            ShotsGameTest.end(t, player, () -> t.assertTrue(calm && player.getHealth() == 100, "it leaves them alone"));
        });
    }

    /** A spark from {@code below} blocks under its middle, straight up. */
    private static void shoot(ServerPlayer player, ArcanaEnemy at, double below) {
        CastManager.fireFrom(player, at.getBoundingBox().getCenter().add(0, -below, 0), new Vec3(0, 1, 0), Spells.SPARK_BOLT);
    }

    private static void platform(GameTestHelper t) {
        for (int x = -1; x <= 8; x++) {
            for (int z = -1; z <= 8; z++) {
                t.setBlock(new BlockPos(x, 11, z), Blocks.BEDROCK);
            }
        }
    }
}
