package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Gold in a real world: {@code ./gradlew :bestiary:runLoadCheck}. */
public class GoldGameTest {

    private static final Vec3 FAR = new Vec3(1.5, 2, 1.5);
    private static final Vec3 MIDDLE = new Vec3(5.0, 2, 5.0);

    /** A kill leaves its worth on the ground, out of reach of a player standing apart, who then walks over it. */
    @GameTest(maxTicks = 80)
    public void aKillPaysWhoeverWalksOverIt(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, FAR);
        ArcanaEnemy adept = BestiaryEntities.of(EnemyType.CINDER_ADEPT).create(t.getLevel(), EntitySpawnReason.COMMAND);
        adept.setPos(t.absoluteVec(MIDDLE));
        adept.setNoAi(true);
        t.getLevel().addFreshEntity(adept);
        adept.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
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
                t.assertValueEqual(before, 0, "gold from afar");
                t.assertValueEqual(Gold.get(player), 30, "gold in the purse");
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

    @GameTest
    public void spendingTakesAllOrNothing(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, FAR);
        Gold.add(player, 100);
        ShotsGameTest.end(t, player, () -> {
            t.assertTrue(!Gold.spend(player, 101) && Gold.get(player) == 100, "too dear");
            t.assertTrue(Gold.spend(player, 60) && Gold.get(player) == 40, "paid");
        });
    }

    private static List<GoldNugget> nuggets(GameTestHelper t) {
        AABB room = new AABB(t.absolutePos(BlockPos.ZERO)).expandTowards(7, 6, 7);
        return t.getLevel().getEntitiesOfClass(GoldNugget.class, room, Entity::isAlive);
    }
}
