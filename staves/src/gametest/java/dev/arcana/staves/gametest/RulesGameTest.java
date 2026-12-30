package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.Kick;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * The rules that take Minecraft out of the game (rules/), checked in a real headless world:
 * {@code ./gradlew :staves:runLoadCheck}. What only a client shows (outline, glow, the leg) is not covered here.
 */
public class RulesGameTest {

    private static final BlockPos POS = new BlockPos(3, 2, 3);

    // --- Destroyed blocks drop nothing ---

    @GameTest
    public void destroyedBlocksDropNothing(GameTestHelper t) {
        for (Block block : new Block[] {Blocks.STONE, Blocks.OAK_LOG, Blocks.DIAMOND_ORE, Blocks.CRAFTING_TABLE}) {
            t.setBlock(POS, block);
            t.getLevel().destroyBlock(t.absolutePos(POS), true);
        }
        t.assertEntityNotPresent(EntityTypes.ITEM);
        t.assertEntityNotPresent(EntityTypes.EXPERIENCE_ORB);
        t.succeed();
    }

    /** Creative mining never drops anything, so the ore is mined with Minecraft's features on. */
    @GameTest
    public void minedOreGivesNothing(GameTestHelper t) {
        t.setBlock(POS, Blocks.COAL_ORE);
        ServerPlayer player = player(t, GameType.SURVIVAL, new ItemStack(Items.DIAMOND_PICKAXE));
        MinecraftFeaturesGameTest.withTheRuleOn(t, () ->
                t.assertTrue(player.gameMode.destroyBlock(t.absolutePos(POS)), "a pickaxe mines with the rule on"));
        t.assertBlockPresent(Blocks.AIR, POS);
        t.assertEntityNotPresent(EntityTypes.ITEM);
        t.assertEntityNotPresent(EntityTypes.EXPERIENCE_ORB);
        t.succeed();
    }

    @GameTest
    public void containersSpillTheirContents(GameTestHelper t) {
        for (Block block : new Block[] {Blocks.CHEST, Blocks.BARREL, Blocks.SHULKER_BOX}) {
            t.setBlock(POS, block);
            Container box = (Container) t.getLevel().getBlockEntity(t.absolutePos(POS));
            box.setItem(0, new ItemStack(Items.DIAMOND, 5));
            box.setItem(9, new ItemStack(Items.DIAMOND_SWORD));
            t.getLevel().destroyBlock(t.absolutePos(POS), true);
            t.assertValueEqual(count(t, Items.DIAMOND), 5, "diamonds spilled from " + block);
            t.assertValueEqual(count(t, Items.DIAMOND_SWORD), 1, "the sword spilled from " + block);
            t.assertValueEqual(count(t, block.asItem()), 0, "the box itself from " + block);
            t.killAllEntities();
        }
        t.succeed();
    }

    @GameTest(maxTicks = 100)
    public void sandLandingOnATorchLeavesNoItem(GameTestHelper t) {
        t.setBlock(POS.below(), Blocks.STONE);
        t.setBlock(POS, Blocks.TORCH);
        t.setBlock(POS.above(3), Blocks.SAND);
        t.runAfterDelay(60, () -> {
            t.assertBlockPresent(Blocks.TORCH, POS);
            t.assertBlockNotPresent(Blocks.SAND, POS.above(3));
            t.assertEntityNotPresent(EntityTypes.FALLING_BLOCK);
            t.assertEntityNotPresent(EntityTypes.ITEM);
            t.succeed();
        });
    }

    // --- Nobody digs by hand ---

    @GameTest
    public void handsAndToolsBreakBlocksOnlyInCreative(GameTestHelper t) {
        t.setBlock(POS, Blocks.DIRT);
        for (Item held : new Item[] {Items.AIR, Items.STICK, Items.DIAMOND_SHOVEL}) {
            player(t, GameType.SURVIVAL, new ItemStack(held)).gameMode.destroyBlock(t.absolutePos(POS));
            t.assertBlockPresent(Blocks.DIRT, POS);
        }
        MinecraftFeaturesGameTest.withTheRuleOn(t, () -> player(t, GameType.SURVIVAL, ItemStack.EMPTY).gameMode
                .destroyBlock(t.absolutePos(POS)));
        t.assertBlockPresent(Blocks.DIRT, POS);
        player(t, GameType.CREATIVE, ItemStack.EMPTY).gameMode.destroyBlock(t.absolutePos(POS));
        t.assertBlockPresent(Blocks.AIR, POS);
        t.succeed();
    }

    // --- The kick ---

    @GameTest(maxTicks = 60)
    public void aKickSendsLooseItemsFlying(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, GameType.SURVIVAL, ItemStack.EMPTY);
        ItemEntity near = t.spawnItem(Items.BRICK, new Vec3(3.5, 2.0, 2.7));
        ItemEntity behind = t.spawnItem(Items.BRICK, new Vec3(3.5, 2.0, 0.2));
        near.setDeltaMovement(Vec3.ZERO);
        behind.setDeltaMovement(Vec3.ZERO);
        double z = near.getZ();
        double zBehind = behind.getZ();
        Kick.start(player);
        t.runAfterDelay(12, () -> {
            t.assertTrue(near.getZ() - z > 1.5, "the item in front flew " + (near.getZ() - z) + " blocks");
            t.assertTrue(Math.abs(behind.getZ() - zBehind) < 0.3, "the item behind stayed");
            t.succeed();
        });
    }

    @GameTest
    public void aKickShovesACreatureAndItDropsItsStaff(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, GameType.SURVIVAL, ItemStack.EMPTY);
        Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 2.9));
        Item staff = ModItems.staff(StaffTier.APPRENTICE);
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(staff));
        float health = husk.getHealth();
        t.assertTrue(Kick.land(player), "the kick connects");
        float lost = health - husk.getHealth();
        t.assertTrue(lost > 0.0f && lost <= 1.0f, "a kick hurts a little: " + lost);
        t.assertTrue(husk.getDeltaMovement().z > 0.3, "pushed away: " + husk.getDeltaMovement());
        t.assertTrue(husk.getMainHandItem().isEmpty(), "the staff is out of its hand");
        t.assertValueEqual(count(t, staff), 1, "staves on the ground");
        t.succeed();
    }

    @GameTest
    public void aKickBreaksNoBlocksAndMissesFarThings(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, GameType.SURVIVAL, ItemStack.EMPTY);
        t.setBlock(3, 2, 3, Blocks.GLASS);
        t.spawnItem(Items.BRICK, new Vec3(3.5, 2.0, 6.5));
        t.assertFalse(Kick.land(player), "nothing within reach");
        t.assertBlockPresent(Blocks.GLASS, 3, 2, 3);
        t.succeed();
    }

    @GameTest
    public void aKickMovesBombsButNotMagicBolts(GameTestHelper t) {
        for (String spell : new String[] {"spark_bolt", "bomb"}) {
            ItemStack staff = new ItemStack(ModItems.staff(StaffTier.CELESTIAL));
            staff.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(List.of(spell)));
            ServerPlayer player = player(t, GameType.SURVIVAL, staff);
            t.assertTrue(CastManager.tryFire(player, staff), spell + " fires");
            boolean kicked = CastManager.kickBombs(t.getLevel(), player.position(), 4.0, new Vec3(0.0, 0.3, 0.6));
            t.assertValueEqual(kicked, spell.equals("bomb"), spell + " can be kicked");
        }
        t.succeed();
    }

    // --- The block tag that keeps its outline ---

    @GameTest
    public void onlyContainersKeepTheirOutline(GameTestHelper t) {
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, ArcanaStaves.id("interactable"));
        for (Block block : new Block[] {Blocks.CHEST, Blocks.BARREL, Blocks.ENDER_CHEST, Blocks.SHULKER_BOX}) {
            t.assertTrue(block.defaultBlockState().is(tag), block + " keeps its outline");
        }
        for (Block block : new Block[] {Blocks.STONE, Blocks.CRAFTING_TABLE, Blocks.FURNACE}) {
            t.assertFalse(block.defaultBlockState().is(tag), block + " has no outline");
        }
        t.succeed();
    }

    // --- Helpers ---

    /** A player standing at (3.5, 2, 1.5) in the test area, looking level toward +z. */
    private static ServerPlayer player(GameTestHelper t, GameType mode, ItemStack held) {
        UUID id = UUID.randomUUID();
        FakePlayer player = FakePlayer.get(t.getLevel(), new GameProfile(id, "t" + id.toString().substring(0, 8)));
        player.setGameMode(mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2.0, 1.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    private static void floor(GameTestHelper t) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                t.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static int count(GameTestHelper t, Item item) {
        return t.getEntities(EntityTypes.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(item))
                .mapToInt(ItemStack::getCount).sum();
    }
}
