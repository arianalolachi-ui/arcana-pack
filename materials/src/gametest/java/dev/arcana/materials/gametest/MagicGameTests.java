package dev.arcana.materials.gametest;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Power;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Powers;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What magic liquids do to whoever wears or has drunk them. */
public final class MagicGameTests {

    private static LivingEntity pig(GameTestHelper helper, int x, int z) {
        helper.setBlock(x, 1, z, Blocks.GLASS);
        return Creatures.pig(helper, new BlockPos(x, 2, z));
    }

    /** What a pig with this stain loses to a hit of 2; a new one each time, for a second hit soon after counts less. */
    private static float hit(GameTestHelper helper, Stain worn, LivingEntity attacker) {
        LivingEntity victim = pig(helper, 2, 2);
        if (worn != null) {
            StainEffects.splash(victim, worn, 1.0);
        }
        victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 2.0F);
        float lost = victim.getMaxHealth() - victim.getHealth();
        victim.discard();
        return lost;
    }

    @GameTest
    public void rageWardAndWeakness(GameTestHelper helper) {
        LivingEntity attacker = pig(helper, 5, 5);
        float plain = hit(helper, null, attacker);
        float weak = hit(helper, Stain.WANING, attacker);
        float warded = hit(helper, Stain.WARDED, attacker);
        StainEffects.splash(attacker, Stain.ENRAGED, 1.0);
        float raging = hit(helper, null, attacker);
        helper.assertTrue(plain > 0 && Math.abs(raging - plain * Power.RAGE_DEALS) < 0.01, "rage hits harder: " + plain + ", " + raging);
        helper.assertTrue(Math.abs(weak - plain * Power.WEAK_TAKES) < 0.01, "weakness takes more: " + weak);
        helper.assertTrue(warded == 0, "a ward takes nothing");
        LivingEntity victim = pig(helper, 2, 2);
        StainEffects.splash(victim, Stain.WARDED, 1.0);
        ModDamage.hurt(helper.getLevel(), victim, ModDamage.ACID, 5);
        helper.assertTrue(victim.getHealth() == victim.getMaxHealth(), "not from acid either");
        victim.discard();
        attacker.discard();
        helper.succeed();
    }

    @GameTest
    public void speedAndVeil(GameTestHelper helper) {
        LivingEntity pig = pig(helper, 3, 3);
        double speed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED);
        StainEffects.splash(pig, Stain.QUICKENED, 1.0);
        helper.assertTrue(Math.abs(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * (1 + Power.HASTE_ADDS)) < 1e-6,
                "faster on its feet");
        StainEffects.clean(pig);
        helper.assertTrue(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "and as before once clean");
        StainEffects.splash(pig, Stain.VEILED, 1.0);
        helper.assertTrue(!pig.canBeSeenAsEnemy(), "nobody goes for who wears a veil");
        StainEffects.splash(pig, Stain.BLOODIED, 0.5);
        helper.assertTrue(pig.canBeSeenAsEnemy(), "unless there is blood on it");
        pig.discard();
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void balmHeals(GameTestHelper helper) {
        LivingEntity pig = pig(helper, 3, 3);
        pig.setHealth(1);
        StainEffects.splash(pig, Stain.MENDING, 1.0);
        helper.startSequence().thenExecuteAfter(41, () -> {
            helper.assertTrue(pig.getHealth() >= 1 + Power.MENDS * 1.7 && pig.getHealth() <= 1 + Power.MENDS * 2.3,
                    "points come back by the second, " + pig.getHealth());
            pig.discard();
        }).thenSucceed();
    }

    /** High above everyone else's tests, for it lands anywhere. */
    @GameTest(maxTicks = 700)
    public void skipwaterThrowsAbout(GameTestHelper helper) {
        LivingEntity pig = Creatures.pig(helper, new BlockPos(3, 90, 3));
        pig.setNoGravity(true);
        Vec3 from = pig.position();
        helper.onEachTick(() -> {
            if (pig.isAlive()) {
                StainEffects.splash(pig, Stain.FLICKERING, 1.0);
            }
        });
        helper.startSequence().thenWaitUntil(() -> {
            double far = pig.position().distanceTo(from);
            helper.assertTrue(far >= Power.BLINK_LEAST - 0.5, "it lands somewhere else, " + far);
        }).thenExecute(pig::discard).thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void dewWinsEnemiesOver(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 1, 7)) {
            helper.setBlock(pos, Blocks.GLASS);
        }
        ArcanaEnemy enemy = BestiaryEntities.of(EnemyType.SHAMBLER).create(helper.getLevel(),
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        enemy.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))));
        helper.getLevel().addFreshEntity(enemy);
        StainEffects.splash(enemy, Stain.CHARMED, 1.0);
        helper.startSequence().thenExecuteAfter(80, () -> {
            helper.assertTrue(enemy.isFriend() && StainEffects.of(enemy).cover(Stain.CHARMED) == 1.0, "a friend for as long as it wears it");
            StainEffects.clean(enemy);
        }).thenExecuteAfter(30, () -> {
            helper.assertTrue(!enemy.isFriend(), "and no longer");
            enemy.discard();
        }).thenSucceed();
    }

    @GameTest(maxTicks = 100)
    public void whatMagicDrinksDo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        double rises = player.getAttributeValue(Levitation.SPEED);
        ItemStack staff = new ItemStack(ModItems.staff(StaffTier.values()[0]));
        staff.set(dev.arcana.staves.registry.ModComponents.STAFF_DATA, StaffData.EMPTY.withMana(0, level.getGameTime()));
        player.getInventory().setItem(0, staff);
        Drinking.swallow(level, player, Material.LIFT, 10);
        Drinking.swallow(level, player, Material.WARD, 5);
        helper.assertTrue(Math.abs(player.getAttributeValue(Levitation.SPEED) - rises * (1 + Power.LIFT_ADDS)) < 1e-6, "rises faster");
        helper.assertTrue(!Powers.has(player, Power.WARD), "a ward only works on the skin");
        dev.arcana.materials.compat.StavesHooks.charge(player, 1.0);
        ItemStack now = player.getInventory().getItem(0);
        double mana = StaffStack.data(now).manaNow(StaffStack.stats(now), level.getGameTime());
        helper.assertTrue(Math.abs(mana - Math.min(StaffStack.stats(now).manaMax(), StaffStack.stats(now).manaChargePerSec())) < 0.01,
                "a second's worth of mana, " + mana);
        player.discard();
        helper.succeed();
    }
}
