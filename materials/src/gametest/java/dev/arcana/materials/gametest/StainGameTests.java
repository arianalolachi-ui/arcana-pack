package dev.arcana.materials.gametest;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.StainEffects;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

/** What materials do to creatures in them. Pigs in glass pits, one material each. */
public final class StainGameTests {

    /** A pig in a pit one block wide and two deep, with a material in its lower block (or nothing). */
    private static LivingEntity pit(GameTestHelper helper, int x, int z, String material) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x + dx, y, z + dz, dx == 0 && dz == 0 && y > 1 ? Blocks.AIR : Blocks.GLASS);
                }
            }
        }
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(x, 2, z));
        fill(helper, x, z, material);
        return pig;
    }

    private static void fill(GameTestHelper helper, int x, int z, String material) {
        helper.setBlock(x, 2, z, material == null ? Blocks.AIR : ModBlocks.all().get(material));
    }

    private static boolean hurt(LivingEntity creature) {
        return creature.getHealth() < creature.getMaxHealth();
    }

    @GameTest(maxTicks = 400)
    public void sludgeBlightsAndWaterWashesItOff(GameTestHelper helper) {
        LivingEntity pig = pit(helper, 2, 2, "blight_sludge");
        LivingEntity clean = pit(helper, 5, 5, null);
        helper.startSequence()
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(StainEffects.of(pig).has(Stain.BLIGHTED), "sludge clings");
                    helper.assertTrue(hurt(pig), "and drains health");
                    helper.assertTrue(!StainEffects.of(clean).any() && !hurt(clean), "nothing happens to a clean pig");
                    fill(helper, 2, 2, "flowing_water");
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(!StainEffects.of(pig).has(Stain.BLIGHTED), "water washes it off");
                    helper.assertTrue(StainEffects.of(pig).has(Stain.SOAKED), "and soaks");
                    pig.setHealth(pig.getMaxHealth());
                    pig.igniteForSeconds(10);
                    clean.igniteForSeconds(10);
                })
                .thenExecuteAfter(45, () -> {
                    helper.assertTrue(!pig.isOnFire() && !hurt(pig), "a soaked pig doesn't burn");
                    helper.assertTrue(clean.isOnFire() && hurt(clean), "a dry one does");
                    clean.extinguishFire();
                    fill(helper, 2, 2, null);
                    StainEffects.splash(pig, Stain.SOAKED, 1.0);
                })
                .thenExecuteAfter(60, () -> {
                    double left = StainEffects.of(pig).cover(Stain.SOAKED);
                    helper.assertTrue(left < 0.97 && left > 0.8, "it dries slowly while standing still, " + left);
                }).thenSucceed();
    }

    @GameTest(maxTicks = 400)
    public void oilSlipsAndBurnsAndOozeSlows(GameTestHelper helper) {
        LivingEntity oily = pit(helper, 2, 2, "oil");
        LivingEntity oozy = pit(helper, 5, 5, "ooze");
        double speed = oozy.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.startSequence()
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(StainEffects.of(oily).has(Stain.OILY) && !hurt(oily), "oil clings and is harmless");
                    helper.assertTrue(oily.getAttributeValue(Attributes.FRICTION_MODIFIER) < 0.6, "but slippery");
                    double now = oozy.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    helper.assertTrue(now < speed * 0.85, "ooze slows, " + now + " of " + speed);
                    StainEffects.clean(oozy);
                    fill(helper, 5, 5, null);
                    helper.assertTrue(oozy.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "a clean pig is as fast as before");
                    oily.igniteForSeconds(1);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(!helper.getBlockState(new BlockPos(2, 2, 2)).is(ModBlocks.all().get("oil")),
                            "a burning pig lights the oil it stands in");
                    fill(helper, 2, 2, null);
                    // No more fuel than what it wears, and one that was never oily to compare with.
                    StainEffects.splash(oily, Stain.OILY, 1.0);
                    oily.setHealth(oily.getMaxHealth());
                    oozy.igniteForSeconds(1);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(oily.isOnFire(), "an oily pig goes on burning");
                    helper.assertTrue(oily.getMaxHealth() - oily.getHealth() >= 2, "and is hurt every second, "
                            + oily.getHealth());
                    helper.assertTrue(!oozy.isOnFire(), "one that isn't stops after its second");
                }).thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void acidAndMoltenRockHurt(GameTestHelper helper) {
        LivingEntity acid = pit(helper, 2, 2, "acid");
        LivingEntity molten = pit(helper, 5, 5, "molten_rock");
        LivingEntity rock = pit(helper, 2, 5, null);
        helper.setBlock(2, 1, 5, ModBlocks.all().get("blighted_rock"));
        LivingEntity sand = pit(helper, 5, 2, "blood");
        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(hurt(acid), "acid hurts");
                    helper.assertTrue(hurt(molten) && molten.isOnFire(), "molten rock hurts and sets alight");
                    helper.assertTrue(hurt(rock), "blighted rock hurts who stands on it");
                    helper.assertTrue(!hurt(sand) && StainEffects.of(sand).has(Stain.BLOODIED), "blood only stains");
                }).thenSucceed();
    }
}
