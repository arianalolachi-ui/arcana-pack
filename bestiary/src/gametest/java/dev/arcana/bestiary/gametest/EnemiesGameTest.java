package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.Brain;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.staves.rules.Kick;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/** The enemies in a real world (entity/): {@code ./gradlew :bestiary:runLoadCheck}. */
public class EnemiesGameTest {

    private static final Vec3 HERE = new Vec3(1.5, 2, 3.5);
    private static final Vec3 THERE = new Vec3(6.0, 2, 3.5);

    /** They are not Minecraft's, so the rule that keeps its mobs out lets them in however they come. */
    @GameTest
    public void everyEnemyIsLetIn(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.STONE);
        for (EnemyType kind : EnemyType.values()) {
            for (EntitySpawnReason reason : new EntitySpawnReason[] {EntitySpawnReason.NATURAL,
                    EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.COMMAND}) {
                ArcanaEnemy enemy = BestiaryEntities.of(kind).spawn(t.getLevel(), t.absolutePos(new BlockPos(3, 2, 3)), reason);
                t.assertTrue(enemy != null && !enemy.isRemoved(), kind + " by " + reason);
                ShotsGameTest.near(t, enemy.getHealth(), kind.stats().maxHealth(), kind + "'s health");
                t.assertTrue(enemy.fireImmune() == (kind == EnemyType.CINDER_ADEPT || kind == EnemyType.CINDERFLY), kind + " and fire");
                enemy.discard();
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 200)
    public void aShamblerComesAndHits(GameTestHelper t) {
        hunt(t, EnemyType.SHAMBLER, 14);
    }

    @GameTest(maxTicks = 200)
    public void aSkitterlingComesAndHits(GameTestHelper t) {
        hunt(t, EnemyType.SKITTERLING, 13);
    }

    @GameTest(maxTicks = 200)
    public void aSapperThrowsBombs(GameTestHelper t) {
        hunt(t, EnemyType.SAPPER, 18.01);
    }

    @GameTest(maxTicks = 200)
    public void aScattergunnerShoots(GameTestHelper t) {
        hunt(t, EnemyType.SCATTERGUNNER, 28.01);
    }

    @GameTest(maxTicks = 200)
    public void aCinderAdeptThrowsFire(GameTestHelper t) {
        hunt(t, EnemyType.CINDER_ADEPT, 40);
    }

    @GameTest(maxTicks = 200)
    public void aBlightBloatSpits(GameTestHelper t) {
        hunt(t, EnemyType.BLIGHT_BLOAT, 12.01);
    }

    @GameTest(maxTicks = 200)
    public void aCausticBloatSpits(GameTestHelper t) {
        hunt(t, EnemyType.CAUSTIC_BLOAT, 12.01);
    }

    @GameTest(maxTicks = 200)
    public void aGnawerComesAndBites(GameTestHelper t) {
        hunt(t, EnemyType.GNAWER, 9.01);
    }

    @GameTest(maxTicks = 200)
    public void aDuskwingSwoops(GameTestHelper t) {
        hunt(t, EnemyType.DUSKWING, 15.01);
    }

    @GameTest(maxTicks = 200)
    public void aCinderflyBurns(GameTestHelper t) {
        hunt(t, EnemyType.CINDERFLY, 15.01);
    }

    /** Flyers hang in the air by themselves, and drop when they die. */
    @GameTest(maxTicks = 100)
    public void flyersFlyUntilTheyDie(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy bloat = put(t, EnemyType.BLIGHT_BLOAT, new Vec3(3.5, 3.6, 3.5));
        double floor = t.absoluteVec(new Vec3(0, 2, 0)).y;
        t.runAfterDelay(40, () -> {
            t.assertTrue(bloat.getY() > floor + 0.2, "it hangs " + (bloat.getY() - floor) + " above the floor");
            bloat.setDeltaMovement(Vec3.ZERO);
            bloat.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
            double from = bloat.getY();
            t.runAfterDelay(12, () -> {
                t.assertTrue(bloat.getY() < from - 0.15, "it fell from " + from + " to " + bloat.getY());
                t.succeed();
            });
        });
    }

    /** It notices the player across the room and hurts them, and one blow or volley takes no more than it should. */
    private static void hunt(GameTestHelper t, EnemyType kind, double mostAtOnce) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy enemy = put(t, kind, HERE);
        t.onEachTick(() -> {
            float taken = 100 - player.getHealth();
            if (taken > 0) {
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(taken >= 4 && taken <= mostAtOnce, kind + " took " + taken + " at once");
                    t.assertTrue(enemy.isAlive(), kind + " is still there");
                });
            }
        });
    }

    @GameTest(maxTicks = 80)
    public void nobodyBothersAPlayerInCreative(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        player.setGameMode(GameType.CREATIVE);
        ArcanaEnemy enemy = put(t, EnemyType.SCATTERGUNNER, HERE);
        t.runAfterDelay(60, () -> ShotsGameTest.end(t, player,
                () -> t.assertTrue(enemy.mindState() == Brain.State.IDLE, "it is " + enemy.mindState())));
    }

    /** A kick sends a bomb at your feet far enough away to do nothing (compat/StavesHooks). */
    @GameTest(maxTicks = 80)
    public void aKickSavesYouFromABomb(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        ArcanaEnemy sapper = still(t, EnemyType.SAPPER);
        sapper.setPos(t.absoluteVec(new Vec3(3.0, 2, 1.6)));
        Vec3 spot = player.position().add(1.0, 0.1, 0);
        Shots.fire(sapper, EnemyShot.BOMB, spot.add(0, 0.3, 0), spot);
        t.runAfterDelay(8, () -> {
            player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(1, -0.3, 0));
            boolean kicked = Kick.land(player);
            t.runAfterDelay(25, () -> ShotsGameTest.end(t, player, () -> {
                t.assertTrue(kicked, "the kick touched something");
                ShotsGameTest.near(t, player.getHealth(), 100, "health after the bomb went off");
            }));
        });
    }

    /** Raiders go for the dead on sight, and the dead hit back. */
    @GameTest(maxTicks = 200)
    public void raidersAndTheDeadFight(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy gunner = put(t, EnemyType.SCATTERGUNNER, HERE);
        ArcanaEnemy dead = put(t, EnemyType.SHAMBLER, THERE);
        t.succeedWhen(() -> t.assertTrue(dead.getHealth() < dead.getMaxHealth() || gunner.getHealth() < gunner.getMaxHealth(),
                "nobody is hurt yet"));
    }

    @GameTest
    public void eachTakesDamageItsOwnWay(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        ArcanaEnemy sapper = still(t, EnemyType.SAPPER);
        sapper.hurtServer(level, EnemyDamage.blast(level, sapper, EnemyShot.BOMB), 10);
        ShotsGameTest.near(t, sapper.getHealth(), 10, "a sapper after a blast of 10");
        sapper.hurtServer(level, level.damageSources().cactus(), 1);
        ShotsGameTest.near(t, sapper.getHealth(), 5, "Minecraft's damage counts five times over");
        sapper.causeFallDamage(30, 1, level.damageSources().fall());
        ShotsGameTest.near(t, sapper.getHealth(), 5, "a long fall");

        ArcanaEnemy adept = still(t, EnemyType.CINDER_ADEPT);
        adept.igniteForSeconds(5);
        adept.hurtServer(level, level.damageSources().lava(), 4);
        ShotsGameTest.near(t, adept.getHealth(), 75, "fire and a Cinder Adept");

        ArcanaEnemy gunner = still(t, EnemyType.SCATTERGUNNER);
        DamageSource shot = level.damageSources().generic();
        Function<DamageSource, Vec3> before = HitRules.hitPoints;
        HitRules.hitPoints = source -> source == shot ? gunner.position().add(0, 1.0, 0) : null;
        gunner.hurtServer(level, shot, 0.2f);
        ShotsGameTest.near(t, gunner.getHealth(), 7, "a shot of 1 to the chest");
        gunner.damageCooldownTime = 0;
        HitRules.hitPoints = source -> source == shot ? gunner.position().add(0, 1.8, 0) : null;
        gunner.hurtServer(level, shot, 0.4f);
        HitRules.hitPoints = before;
        ShotsGameTest.near(t, gunner.getHealth(), 2, "a shot of 2 to the head");
        t.succeed();
    }

    @GameTest(maxTicks = 60)
    public void waterPutsOutACinderAdept(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.STONE);
        ArcanaEnemy adept = put(t, EnemyType.CINDER_ADEPT, new Vec3(3.5, 2, 3.5));
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                t.setBlock(new BlockPos(x, 2, z), Blocks.WATER);
            }
        }
        t.runAfterDelay(40, () -> {
            float taken = adept.getMaxHealth() - adept.getHealth();
            t.assertTrue(taken >= 25 && taken <= 63, "two seconds in water take about 50, took " + taken);
            t.succeed();
        });
    }

    private static ArcanaEnemy put(GameTestHelper t, EnemyType kind, Vec3 where) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(t.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = t.absoluteVec(where);
        enemy.snapTo(at.x, at.y, at.z, 0, 0);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }

    /** One that does nothing by itself. */
    private static ArcanaEnemy still(GameTestHelper t, EnemyType kind) {
        ArcanaEnemy enemy = put(t, kind, new Vec3(3.5, 2, 3.5));
        enemy.setNoAi(true);
        return enemy;
    }
}
