package dev.arcana.bestiary.gametest;

import com.mojang.serialization.JsonOps;
import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.engine.BossRules;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.health.EnemyHealth;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The host's setting for the enemies' health, in a real world. It holds for all of it, so nothing else runs beside these. */
public class EnemyHealthGameTest {

    private static final Vec3 HERE = new Vec3(3.5, 2, 3.5);

    /** Twice the health: half the share for the same blow, at once for those already there, who keep the share they have. */
    @GameTest(environment = "arcana_bestiary_gametest:tough_1")
    public void theSameBlowCountsForLess(GameTestHelper t) {
        with(t, server -> {
            ArcanaEnemy enemy = enemy(t, EnemyType.WARCALLER);
            float full = enemy.getHealth();
            hit(t, enemy, 20);
            float once = full - enemy.getHealth();
            t.assertTrue(once > 1, "it is hurt: " + once);
            float share = enemy.getHealth();
            EnemyHealth.set(server, 8);
            t.assertTrue(enemy.getHealth() == share && enemy.getMaxHealth() == full, "it keeps its share");
            hit(t, enemy, 20);
            ShotsGameTest.near(t, share - enemy.getHealth(), once / 2, "at 2x half as much");
            float before = enemy.getHealth();
            enemy.heal(4);
            ShotsGameTest.near(t, enemy.getHealth() - before, 2, "and healing does half as much too");
            enemy.befriend(0);
            before = enemy.getHealth();
            hit(t, enemy, 20);
            ShotsGameTest.near(t, before - enemy.getHealth(), once, "but not for a friend");
            enemy.discard();
        });
    }

    /** The biggest ones, over what Minecraft allows: each takes three times what it stands, and pays what it always pays. */
    @GameTest(environment = "arcana_bestiary_gametest:tough_2")
    public void theBiggestAtThreeTimes(GameTestHelper t) {
        with(t, server -> {
            for (EnemyType kind : new EnemyType[] {EnemyType.DELVEWORM, EnemyType.WROTH_KEEPER, EnemyType.WRIGHTLING}) {
                int[] gold = new int[2];
                for (int i = 0; i < 2; i++) {
                    EnemyHealth.set(server, i == 0 ? Toughness.NORMAL : Toughness.MOST);
                    double times = i == 0 ? 1 : 3;
                    ArcanaEnemy enemy = enemy(t, kind);
                    enemy.fromLayer(6);
                    double health = dev.arcana.bestiary.engine.Depth.health(kind, 6);
                    double each = health * times / 10;
                    for (int n = 0; n < 9; n++) {
                        hit(t, enemy, (float) (each / melee(kind)));
                    }
                    t.assertTrue(enemy.isAlive() && Math.abs(enemy.getHealth() / enemy.getMaxHealth() - 0.1) < 0.01,
                            kind + " has a tenth left at " + times + "x: " + enemy.getHealth());
                    hit(t, enemy, (float) (each * 1.05 / melee(kind)));
                    t.assertTrue(!enemy.isAlive(), kind + " dies when it should at " + times + "x");
                    AABB around = new AABB(t.absolutePos(new BlockPos(3, 2, 3))).inflate(6);
                    for (GoldNugget nugget : t.getLevel().getEntitiesOfClass(GoldNugget.class, around)) {
                        gold[i] += nugget.amount();
                        nugget.discard();
                    }
                    enemy.discard();
                }
                t.assertValueEqual(gold[1], gold[0], "gold of " + kind);
            }
            Deepwright boss = BossFight.place(t.getLevel(), t.absoluteVec(new Vec3(3.5, 12, 3.5)), 0);
            boss.wake();
            EnemyHealth.set(server, Toughness.MOST);
            ServerLevel level = t.getLevel();
            double full = BossRules.health(0);
            // Blows count double against it.
            boss.hurtServer(level, level.damageSources().mobAttack(boss), 300);
            double left = boss.health();
            BossFight.clear(level);
            ShotsGameTest.near(t, left, full - 200, "the boss at 3x");
        });
    }

    /** Only the owner of the world may change it. It is saved, and stays within its steps. */
    @GameTest(environment = "arcana_bestiary_gametest:tough_3")
    public void onlyTheHostChangesIt(GameTestHelper t) {
        with(t, server -> {
            ServerPlayer guest = TestPlayers.join(t, HERE);
            try {
                t.assertTrue(!EnemyHealth.mayChange(guest), "a guest");
                EnemyHealth.wants(guest, 12);
                t.assertValueEqual(EnemyHealth.get(server), 4, "a guest's client can't change it");
                server.getCommands().performPrefixedCommand(guest.createCommandSourceStack(), "enemyhealth 2");
                t.assertValueEqual(EnemyHealth.get(server), 4, "nor their command");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "enemyhealth 1.75");
                t.assertValueEqual(EnemyHealth.get(server), 7, "the server's own can");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "enemyhealth 1.8");
                t.assertValueEqual(EnemyHealth.get(server), 7, "not between the steps");
            } finally {
                TestPlayers.leave(t, guest);
            }
            EnemyHealth copy = EnemyHealth.CODEC.parse(JsonOps.INSTANCE, JsonOps.INSTANCE.createMap(java.util.Map.of(
                    JsonOps.INSTANCE.createString("quarters"), JsonOps.INSTANCE.createInt(7)))).getOrThrow();
            t.assertTrue(copy.quarters() == 7 && EnemyHealth.CODEC.encodeStart(JsonOps.INSTANCE, copy).getOrThrow().toString().contains("7"), "saved");
            EnemyHealth.set(server, 100);
            t.assertValueEqual(EnemyHealth.get(server), 12, "3x at most");
        });
    }

    private static double melee(EnemyType kind) {
        return kind.stats().damageTaken(dev.arcana.bestiary.engine.DamageType.MELEE, 1.0, false);
    }

    private static void hit(GameTestHelper t, ArcanaEnemy enemy, float points) {
        // By itself, so that nobody comes to help. A blow of an enemy is in our points.
        enemy.hurtServer(t.getLevel(), dev.arcana.bestiary.combat.EnemyDamage.blow(t.getLevel(), enemy), points);
    }

    private static ArcanaEnemy enemy(GameTestHelper t, EnemyType kind) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(t.getLevel(), EntitySpawnReason.COMMAND);
        enemy.setPos(t.absoluteVec(HERE));
        enemy.setNoAi(true);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }

    private interface Body {
        void run(MinecraftServer server);
    }

    /** From normal, and back to normal whatever happens. */
    private static void with(GameTestHelper t, Body body) {
        MinecraftServer server = t.getLevel().getServer();
        EnemyHealth.set(server, Toughness.NORMAL);
        try {
            body.run(server);
        } finally {
            EnemyHealth.set(server, Toughness.NORMAL);
        }
        t.succeed();
    }
}
