package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.health.PlayerHealth;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * Player health in a real world (health/): {@code ./gradlew :bestiary:runLoadCheck}. Each test runs within one tick, so
 * the one that turns the rules off can't be seen by the others.
 */
public class PlayerHealthGameTest {

    private static final BlockPos POS = new BlockPos(3, 2, 3);

    @GameTest
    public void aPlayerHasAHundred(GameTestHelper t) {
        with(t, player -> {
            health(t, player, 100, "on joining");
            near(t, player.getMaxHealth(), 100, "maximum");
            t.assertTrue(PlayerHealth.has(player), "on the pack's rules");
        });
        t.succeed();
    }

    @GameTest
    public void minecraftsDamageCountsFiveTimes(GameTestHelper t) {
        with(t, player -> {
            hurt(t, player, sources(t).cactus(), 1);
            health(t, player, 95, "after a cactus");
            hurt(t, player, sources(t).cactus(), 1);
            health(t, player, 95, "after touching it again at once: the protection against fire and cactus stays");
        });
        with(t, player -> {
            hurt(t, player, sources(t).explosion(null, null), 10);
            health(t, player, 80, "after an explosion");
        });
        t.succeed();
    }

    /** The staves mod's own blast: 43 is what a Bomb does at its centre. Its number counts as it is, and is only cut. */
    @GameTest
    public void aStaffsBlastIsCutLikeAnyExplosion(GameTestHelper t) {
        ResourceKey<DamageType> blast = ResourceKey.create(Registries.DAMAGE_TYPE,
                Identifier.fromNamespaceAndPath("arcana_staves", "spell_blast"));
        with(t, player -> {
            hurt(t, player, sources(t).source(blast, player, player), 43);
            health(t, player, 82.8, "after the blast of one's own Bomb");
        });
        t.succeed();
    }

    @GameTest
    public void everyHitOfOurOwnLands(GameTestHelper t) {
        with(t, player -> with(t, other -> {
            DamageSource bolt = sources(t).indirectMagic(other, other); // what a staff deals
            hurt(t, player, bolt, 3);
            hurt(t, player, bolt, 3);
            hurt(t, player, bolt, 2);
            health(t, player, 92, "after three bolts in one tick");
            hurt(t, player, sources(t).cactus(), 1);
            health(t, player, 87, "after a cactus right after the bolts");
            hurt(t, player, bolt, 3);
            health(t, player, 84, "after a bolt right after the cactus");
            hurt(t, player, sources(t).cactus(), 1);
            health(t, player, 84, "after the cactus again: the bolt did not end its protection");
            player.damageCooldownTime = 10; // the cactus can hurt again from here on
            hurt(t, player, bolt, 3);
            hurt(t, player, sources(t).cactus(), 1);
            health(t, player, 76, "after another bolt and cactus: the bolt did not stretch the protection either");

            LivingEntity enemy = TestEnemy.TYPE.create(t.getLevel(), EntitySpawnReason.NATURAL);
            enemy.snapTo(t.absoluteVec(Vec3.atBottomCenterOf(POS)));
            float before = enemy.getHealth();
            hurt(t, enemy, bolt, 3);
            hurt(t, enemy, bolt, 3);
            near(t, before - enemy.getHealth(), 6, "an enemy takes two bolts in one tick");
        }));
        t.succeed();
    }

    @GameTest
    public void fallingTakesNothing(GameTestHelper t) {
        with(t, player -> {
            player.causeFallDamage(60, 1.0f, sources(t).fall());
            hurt(t, player, sources(t).enderPearl(), 5);
            health(t, player, 100, "after a long fall and an ender pearl");
        });
        t.succeed();
    }

    @GameTest
    public void nothingHealsByItself(GameTestHelper t) {
        with(t, player -> {
            player.setHealth(50);
            player.getFoodData().setSaturation(20);
            eat(player, 200);
            health(t, player, 50, "on a full stomach");
            player.getFoodData().setFoodLevel(0);
            player.getFoodData().setSaturation(0);
            eat(player, 200);
            health(t, player, 50, "on an empty one");
            t.assertValueEqual(player.getFoodData().getFoodLevel(), 20, "food level");
            peaceful(t, player);
            health(t, player, 50, "on Peaceful");
        });
        t.succeed();
    }

    @GameTest
    public void minecraftsHealingCountsFiveTimes(GameTestHelper t) {
        with(t, player -> {
            player.setHealth(50);
            player.heal(1);
            health(t, player, 55, "after one half-heart");
            MobEffects.INSTANT_HEALTH.value().applyInstantaneousEffect(t.getLevel(), null, null, player, 0, 1.0);
            health(t, player, 75, "after a healing potion of two hearts");
            player.heal(100);
            health(t, player, 100, "never over the maximum");
        });
        t.succeed();
    }

    @GameTest
    public void dyingAndComingBack(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        ServerPlayer player = join(t);
        hurt(t, player, sources(t).genericKill(), Float.MAX_VALUE);
        t.assertTrue(player.isDeadOrDying(), "/kill still kills");
        ServerPlayer back = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            health(t, back, 100, "after coming back");
        } finally {
            server.getPlayerList().remove(back);
        }
        t.succeed();
    }

    /** /gamerule arcana_bestiary:player_health false gives Minecraft's health back, and true ours. */
    @GameTest
    public void theSwitch(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        with(t, player -> {
            player.setHealth(50);
            try {
                rule(level, false);
                t.assertFalse(PlayerHealth.has(player), "off: on Minecraft's rules");
                near(t, player.getMaxHealth(), 20, "off: maximum");
                health(t, player, 10, "off: still half");
                hurt(t, player, sources(t).cactus(), 1);
                health(t, player, 9, "off: after a cactus");
                player.damageCooldownTime = 0;
                player.causeFallDamage(5, 1.0f, sources(t).fall());
                health(t, player, 7, "off: after a fall of 5 blocks");
                player.heal(1);
                health(t, player, 8, "off: after one half-heart");
                player.getFoodData().setSaturation(20);
                eat(player, 10);
                health(t, player, 9, "off: healing on a full stomach");
                peaceful(t, player);
                health(t, player, 10, "off: healing on Peaceful");
            } finally {
                rule(level, true);
            }
            near(t, player.getMaxHealth(), 100, "on again: maximum");
            health(t, player, 50, "on again: still half");
        });
        t.succeed();
    }

    // helpers

    private static void with(GameTestHelper t, Consumer<ServerPlayer> test) {
        ServerPlayer player = join(t);
        try {
            test.accept(player);
        } finally {
            t.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** A real player who joins the server like any other, only without anyone at the other end. */
    private static ServerPlayer join(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(Vec3.atBottomCenterOf(POS));
        player.snapTo(at.x, at.y, at.z);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private static DamageSources sources(GameTestHelper t) {
        return t.getLevel().damageSources();
    }

    private static void hurt(GameTestHelper t, LivingEntity entity, DamageSource source, float amount) {
        entity.hurtServer(t.getLevel(), source, amount);
    }

    private static void eat(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.getFoodData().tick(player);
        }
    }

    /** One second of a player's own healing on Peaceful. */
    private static void peaceful(GameTestHelper t, ServerPlayer player) {
        MinecraftServer server = t.getLevel().getServer();
        Difficulty before = t.getLevel().getDifficulty();
        try {
            server.setDifficulty(Difficulty.PEACEFUL, true);
            t.assertTrue(t.getLevel().getDifficulty() == Difficulty.PEACEFUL, "Peaceful is on");
            player.tickCount = 20;
            Method regenerate = ServerPlayer.class.getDeclaredMethod("tickRegeneration");
            regenerate.setAccessible(true);
            regenerate.invoke(player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            server.setDifficulty(before, true);
        }
    }

    private static void rule(ServerLevel level, boolean on) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                "gamerule arcana_bestiary:player_health " + on);
    }

    private static void health(GameTestHelper t, LivingEntity entity, double expected, String when) {
        near(t, entity.getHealth(), expected, "health " + when);
    }

    private static void near(GameTestHelper t, double got, double expected, String what) {
        t.assertTrue(Math.abs(got - expected) < 0.01, what + ": expected " + expected + ", got " + got);
    }
}
