package dev.arcana.materials.gametest;

import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.flask.FlaskItem;
import dev.arcana.materials.flask.Flasks;
import dev.arcana.materials.flask.ThrownFlask;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Flask;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.materials.world.StainEffects;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Flasks on real blocks: filling, breaking, and what drinking leaves in a stomach. */
public final class FlaskGameTests {

    private static double amount(GameTestHelper helper, Material liquid) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            byte cell = ModBlocks.cell(helper.getBlockState(pos));
            n += Cells.material(cell) == liquid ? Cells.amount(cell) : 0;
        }
        return n / (double) Cells.FULL;
    }

    private static void room(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            boolean edge = pos.getX() % 7 == 0 || pos.getY() % 7 == 0 || pos.getZ() % 7 == 0;
            helper.setBlock(pos, edge ? Blocks.GLASS : Blocks.AIR);
        }
    }

    @GameTest
    public void flasksFill(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 5, 1, 5)) {
            helper.setBlock(pos, ModBlocks.all().get("oil"));
        }
        LivingEntity body = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        ItemStack stack = new ItemStack(Flasks.FLASK);
        Flasks.suck(level, body.getBoundingBox(), stack, 12);
        helper.assertTrue(FlaskItem.contents(stack).equals(Flask.of(Material.OIL, 12)) && amount(helper, Material.OIL) == 14.5,
                "a block and a half goes in, and is gone from the pool: " + FlaskItem.contents(stack));
        for (int i = 0; i < 20; i++) {
            Flasks.suck(level, body.getBoundingBox().inflate(3, 0, 3), stack, 12);
        }
        helper.assertTrue(FlaskItem.contents(stack).room() == 0 && amount(helper, Material.OIL) == 6, "ten blocks fill it, "
                + amount(helper, Material.OIL) + " left");
        ItemEntity lying = new ItemEntity(level, body.getX(), body.getY(), body.getZ(), new ItemStack(Flasks.FLASK));
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 5, 1, 5)) {
            helper.setBlock(pos, ModBlocks.all().get("acid"));
        }
        Flasks.lying(level, lying, 5);
        helper.assertTrue(FlaskItem.contents(lying.getItem()).amount(Material.ACID) > 0, "one on the ground fills too");
        body.discard();
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void flasksBreak(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(5, 1, 3));
        LivingEntity thrower = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 3));
        Flask mix = Flask.of(Material.BLOOD, 60).with(Material.OIL, 20);
        // Checked at once: a moment later it also matters what the pig ends up standing in.
        Flasks.shatter(level, pig.position().add(-0.7, 0.5, 0), mix);
        helper.assertTrue(StainEffects.of(pig).has(Stain.BLOODIED) && !StainEffects.of(thrower).any(),
                "whoever it hits is covered, and nobody else");
        helper.assertTrue(ModBlocks.materialId(level.getBlockState(BlockPos.containing(pig.position().add(-0.7, 0.5, 0))))
                == Material.BLOOD.id(), "what there is most of lands in the middle");
        room(helper);
        ThrownFlask flask = new ThrownFlask(level, thrower, FlaskItem.with(mix));
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
        flask.setPos(at);
        flask.setDeltaMovement(0.5, -0.2, 0);
        level.addFreshEntity(flask);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!flask.isAlive(), "it lands"))
                .thenExecute(() -> {
                    helper.assertTrue(amount(helper, Material.BLOOD) == 7.5 && amount(helper, Material.OIL) == 2.5,
                            "everything in it is there: " + amount(helper, Material.BLOOD) + " and " + amount(helper, Material.OIL));
                    pig.discard();
                    thrower.discard();
                }).thenSucceed();
    }

    @GameTest
    public void whatYouDrink(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        int[] told = {0};
        Drinking.onDrink((who, m, eighths) -> told[0] += who == player && m == Material.SPIRITS ? eighths : 0);
        Drinking.swallow(level, player, Material.SPIRITS, 10);
        Drinking.swallow(level, player, Material.VENOM, 5);
        Stomach stomach = Drinking.of(player);
        helper.assertTrue(told[0] == 10, "perks hear of it");
        helper.assertTrue(stomach.left(Stomach.Effect.DRUNK) == 30 && stomach.left(Stomach.Effect.POISONED) == 6
                && stomach.fullness() > 0.02, "it stays in the stomach");
        player.discard();
        helper.succeed();
    }
}
