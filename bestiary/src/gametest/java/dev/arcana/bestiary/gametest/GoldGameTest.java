package dev.arcana.bestiary.gametest;

import com.mojang.serialization.JsonOps;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.SharedPurse;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.gold.PurseData;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Gold in a real world: {@code ./gradlew :bestiary:runLoadCheck}. There is one purse for everyone in it, so these tests don't
 * run beside those in which enemies die.
 */
public class GoldGameTest {

    private static final String ALONE = "arcana_bestiary_gametest:gold";
    private static final String ALONE_2 = "arcana_bestiary_gametest:gold_2";
    private static final String ALONE_3 = "arcana_bestiary_gametest:gold_3";
    private static final String ALONE_4 = "arcana_bestiary_gametest:gold_4";
    private static final Vec3 FAR = new Vec3(1.5, 2, 1.5);
    private static final Vec3 MIDDLE = new Vec3(5.0, 2, 5.0);

    /** A kill leaves its worth on the ground, out of reach of a player standing apart, who then walks over it. */
    @GameTest(maxTicks = 80, environment = ALONE)
    public void aKillPaysWhoeverWalksOverIt(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, FAR);
        ArcanaEnemy adept = BestiaryEntities.of(EnemyType.CINDER_ADEPT).create(t.getLevel(), EntitySpawnReason.COMMAND);
        adept.setPos(t.absoluteVec(MIDDLE));
        adept.setNoAi(true);
        t.getLevel().addFreshEntity(adept);
        adept.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
        int start = Gold.get(player);
        t.runAfterDelay(20, () -> {
            List<GoldNugget> lying = nuggets(t);
            int worth = lying.stream().mapToInt(GoldNugget::amount).sum();
            int before = Gold.get(player);
            for (GoldNugget nugget : lying) {
                nugget.setPos(player.position());
            }
            t.runAfterDelay(5, () -> ShotsGameTest.end(t, player, () -> {
                t.assertValueEqual(lying.size(), 3, "nuggets");
                t.assertValueEqual(worth, 30, "gold on the ground");
                t.assertValueEqual(before, start, "gold from afar");
                t.assertValueEqual(Gold.get(player), start + 30, "gold in the purse");
                t.assertTrue(nuggets(t).isEmpty(), "nothing left lying");
            }));
        });
    }

    @GameTest(maxTicks = 340)
    public void goldVanishesAfterFifteenSeconds(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        GoldNugget.drop(t.getLevel(), t.absoluteVec(MIDDLE), 10);
        t.runAfterDelay(290, () -> t.assertValueEqual(nuggets(t).size(), 1, "nuggets just before"));
        t.runAfterDelay(310, () -> {
            t.assertTrue(nuggets(t).isEmpty(), "it is gone");
            t.succeed();
        });
    }

    /** Two players, one nugget between them: it counts once, both have it, and what one spends the other can't. */
    @GameTest(maxTicks = 60, environment = ALONE_2)
    public void twoShareOnePurse(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        MinecraftServer server = t.getLevel().getServer();
        ServerPlayer ann = TestPlayers.join(t, FAR);
        ServerPlayer ben = TestPlayers.join(t, FAR);
        Gold.spend(ann, Gold.get(ann));
        GoldNugget.drop(t.getLevel(), ann.position(), 10);
        t.runAfterDelay(20, () -> {
            try {
                t.assertTrue(nuggets(t).isEmpty(), "taken");
                t.assertTrue(Gold.get(ann) == 10 && Gold.get(ben) == 10 && Gold.get(server) == 10, "once, for both: " + Gold.get(server));
                Gold.add(ben, 90);
                t.assertTrue(!Gold.spend(ann, 101) && Gold.get(ann) == 100, "too dear");
                t.assertTrue(Gold.spend(ann, 60) && !Gold.spend(ben, 60), "both want it in the same tick: only the first pays");
                t.assertTrue(Gold.get(ann) == 40 && Gold.get(ben) == 40, "and never below nothing: " + Gold.get(ben));
            } finally {
                TestPlayers.leave(t, ann);
                TestPlayers.leave(t, ben);
            }
            t.succeed();
        });
    }

    /** Leaving, joining and dying neither bring gold nor take any, and it is saved with the world. */
    @GameTest(environment = ALONE_3)
    public void nobodyTakesItAlong(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        ServerPlayer ann = TestPlayers.join(t, FAR);
        Gold.spend(ann, Gold.get(ann));
        Gold.add(ann, 70);
        ServerPlayer ben = TestPlayers.join(t, FAR);
        int joined = Gold.get(ben);
        ben.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        int died = Gold.get(ann);
        TestPlayers.leave(t, ben);
        TestPlayers.leave(t, ann);
        int alone = Gold.get(server);
        PurseData copy = PurseData.CODEC.parse(JsonOps.INSTANCE,
                PurseData.CODEC.encodeStart(JsonOps.INSTANCE, PurseData.of(server)).getOrThrow()).getOrThrow();
        t.assertTrue(joined == 70 && died == 70 && alone == 70, "always 70: " + joined + ", " + died + ", " + alone);
        t.assertValueEqual(copy.purse().gold(), 70, "saved");
        t.succeed();
    }

    /** Players from the time when each had a purse: theirs are added together once, but not after a new run has started. */
    @GameTest(environment = ALONE_4)
    public void oldPursesAreAddedOnce(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        ServerPlayer ann = TestPlayers.join(t, FAR);
        ServerPlayer ben = TestPlayers.join(t, FAR);
        try {
            // As in a world that has never had one purse: this one is kept from one test run to the next.
            server.getDataStorage().set(PurseData.TYPE, new PurseData(new SharedPurse()));
            joinWith(t, ann, 45);
            joinWith(t, ben, 30);
            t.assertValueEqual(Gold.get(server), 75, "both together");
            ServerPlayerEvents.JOIN.invoker().onJoin(ann);
            t.assertValueEqual(Gold.get(server), 75, "but only once");
            Gold.clear(server);
            joinWith(t, ben, 30);
            t.assertValueEqual(Gold.get(server), 0, "a new run has none of it");
        } finally {
            TestPlayers.leave(t, ann);
            TestPlayers.leave(t, ben);
        }
        t.succeed();
    }

    /** Joins as from a world saved before there was one purse, with what that saved. */
    private static void joinWith(GameTestHelper t, ServerPlayer player, int gold) {
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, t.getLevel().registryAccess());
        player.saveWithoutId(saved);
        CompoundTag all = saved.buildResult();
        CompoundTag attached = all.getCompoundOrEmpty("fabric:attachments");
        attached.putInt("arcana_bestiary:gold", gold);
        all.put("fabric:attachments", attached);
        player.load(TagValueInput.create(ProblemReporter.DISCARDING, t.getLevel().registryAccess(), all));
        ServerPlayerEvents.JOIN.invoker().onJoin(player);
    }

    private static List<GoldNugget> nuggets(GameTestHelper t) {
        AABB room = new AABB(t.absolutePos(BlockPos.ZERO)).expandTowards(7, 6, 7);
        return t.getLevel().getEntitiesOfClass(GoldNugget.class, room, Entity::isAlive);
    }
}
