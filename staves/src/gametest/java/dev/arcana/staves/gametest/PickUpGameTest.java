package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.PickUp;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** Items on the ground are taken with the use key, not by walking over them (rules/PickUp). */
public class PickUpGameTest {

    private static final Vec3 AT = new Vec3(3.5, 2.0, 3.5);

    @GameTest
    public void walkingOverAnItemLeavesIt(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        ItemEntity bricks = drop(t, new ItemStack(Items.BRICK, 3));
        bricks.playerTouch(player);
        t.assertTrue(bricks.isAlive() && count(player, Items.BRICK) == 0, "touching bricks does nothing");
        t.assertTrue(PickUp.take(player, bricks), "the key takes them");
        t.assertTrue(!bricks.isAlive() && count(player, Items.BRICK) == 3, "all three");
        t.assertTrue(!PickUp.take(player, bricks), "but only once");

        drop(t, new ItemStack(Items.GOLD_NUGGET)).playerTouch(player);
        t.assertValueEqual(count(player, Items.GOLD_NUGGET), 1, "nuggets taken by touch, with the tag");
        t.succeed();
    }

    @GameTest
    public void creativeAndTheRuleKeepMinecraftsWay(GameTestHelper t) {
        ServerPlayer builder = player(t, GameType.CREATIVE);
        drop(t, new ItemStack(Items.BRICK)).playerTouch(builder);
        t.assertValueEqual(count(builder, Items.BRICK), 1, "bricks touched in Creative");
        MinecraftFeaturesGameTest.withTheRuleOn(t, () -> {
            ServerPlayer player = player(t, GameType.SURVIVAL);
            drop(t, new ItemStack(Items.BRICK)).playerTouch(player);
            t.assertValueEqual(count(player, Items.BRICK), 1, "bricks touched with the rule on");
        });
        t.succeed();
    }

    @GameTest
    public void withoutRoomItChangesPlacesWithTheHand(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        ItemStack mine = named(StaffTier.APPRENTICE, "mine");
        player.setItemInHand(InteractionHand.MAIN_HAND, mine);
        t.assertTrue(PickUp.take(player, drop(t, named(StaffTier.ADEPT, "found"))), "taken");
        t.assertValueEqual(player.getMainHandItem().getHoverName().getString(), "found", "in the hand");
        List<ItemEntity> ground = t.getEntities(EntityTypes.ITEM);
        t.assertTrue(ground.size() == 1 && ground.getFirst().getItem().getHoverName().getString().equals("mine"),
                "the old staff lies there");
        t.assertTrue(PickUp.take(player, ground.getFirst()), "and can be swapped back at once");
        t.assertValueEqual(player.getMainHandItem().getHoverName().getString(), "mine", "in the hand again");
        t.succeed();
    }

    @GameTest
    public void whatDoesNotFitStaysOnTheGround(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, i == 5 ? 60 : 64));
        }
        t.assertTrue(PickUp.take(player, drop(t, new ItemStack(Items.STONE, 10))), "taken");
        List<ItemEntity> ground = t.getEntities(EntityTypes.ITEM);
        t.assertTrue(ground.size() == 1 && ground.getFirst().getItem().getCount() == 6, "6 of 10 stay");
        t.assertValueEqual(player.getInventory().getItem(5).getCount(), 64, "the pile is full");
        t.succeed();
    }

    /** They go into the stock of loose spells, which has a size of its own (component/SpellStock). */
    @GameTest
    public void aSpellStaysOnTheGroundWhenTheStockIsFull(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        for (int i = 0; i < SpellStock.ROOM; i++) {
            t.assertTrue(PickUp.take(player, drop(t, SpellStack.of("bomb"))), "room for number " + (i + 1));
        }
        t.assertTrue(player.getInventory().getItem(0).isEmpty(), "they keep clear of the hotbar");
        ItemEntity more = drop(t, SpellStack.of("bomb"));
        t.assertTrue(!PickUp.take(player, more) && more.isAlive(), "one too many stays on the ground");
        t.assertTrue(PickUp.take(player, drop(t, named(StaffTier.ADEPT, "found"))), "a staff still fits");
        t.assertValueEqual(SpellStock.slots(player).size(), SpellStock.ROOM, "spells");
        t.succeed();
    }

    /** Both press the key in the same tick: the second one's press names an item that is gone. */
    @GameTest
    public void twoPlayersReachingForOneItem(GameTestHelper t) {
        ServerPlayer first = player(t, GameType.SURVIVAL);
        ServerPlayer second = player(t, GameType.SURVIVAL);
        ItemEntity staff = drop(t, named(StaffTier.ADEPT, "found"));
        t.assertTrue(PickUp.take(first, staff), "the first gets it");
        t.assertTrue(!PickUp.take(second, staff), "the second doesn't");
        t.assertTrue(t.getLevel().getEntity(staff.getId()) == null, "it is gone for later presses too");
        t.assertValueEqual(count(first, staffItem()) + count(second, staffItem()), 1, "staffs in all");
        t.succeed();
    }

    /** One swaps, the other was after the same staff: that one gets nothing, and may then take what was put down. */
    @GameTest
    public void twoPlayersAndASwap(GameTestHelper t) {
        ServerPlayer full = player(t, GameType.SURVIVAL);
        for (int i = 0; i < full.getInventory().getNonEquipmentItems().size(); i++) {
            full.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        full.setItemInHand(InteractionHand.MAIN_HAND, named(StaffTier.APPRENTICE, "put down"));
        ServerPlayer second = player(t, GameType.SURVIVAL);
        ItemEntity staff = drop(t, named(StaffTier.ADEPT, "found"));
        t.assertTrue(PickUp.take(full, staff) && !PickUp.take(second, staff), "only the first gets it");
        t.assertTrue(second.getInventory().isEmpty(), "the second has nothing");
        List<ItemEntity> ground = t.getEntities(EntityTypes.ITEM);
        t.assertTrue(ground.size() == 1 && PickUp.take(second, ground.getFirst()), "one staff was put down, and taken");
        t.assertValueEqual(second.getInventory().getItem(0).getHoverName().getString(), "put down", "the second's staff");
        t.assertTrue(t.getEntities(EntityTypes.ITEM).isEmpty(), "nothing is left");
        t.succeed();
    }

    /** Two piles' worth of room between them: nothing is lost and nothing doubled. */
    @GameTest
    public void twoPlayersShareAPile(GameTestHelper t) {
        ServerPlayer full = player(t, GameType.SURVIVAL);
        for (int i = 0; i < full.getInventory().getNonEquipmentItems().size(); i++) {
            full.getInventory().setItem(i, i == 0 ? new ItemStack(Items.BRICK, 60) : new ItemStack(Items.STONE, 64));
        }
        ServerPlayer second = player(t, GameType.SURVIVAL);
        ItemEntity pile = drop(t, new ItemStack(Items.BRICK, 10));
        t.assertTrue(PickUp.take(full, pile) && !PickUp.take(second, pile), "the first takes what fits");
        t.assertTrue(PickUp.take(second, t.getEntities(EntityTypes.ITEM).getFirst()), "the second takes the rest");
        t.assertValueEqual(count(full, Items.BRICK), 64, "the first's bricks");
        t.assertValueEqual(count(second, Items.BRICK), 6, "the second's bricks");
        t.succeed();
    }

    private static Item staffItem() {
        return ModItems.staff(StaffTier.ADEPT);
    }

    @GameTest
    public void notFromAfarAndNotWhatNobodyMayTake(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        ItemEntity shown = drop(t, new ItemStack(Items.BRICK));
        shown.setNeverPickUp();
        t.assertTrue(!PickUp.take(player, shown), "an item on show stays");
        ItemEntity far = drop(t, new ItemStack(Items.BRICK));
        far.setPos(player.position().add(0, 9, 0));
        t.assertTrue(!PickUp.take(player, far), "too far");
        player.setGameMode(GameType.SPECTATOR);
        t.assertTrue(!PickUp.take(player, drop(t, new ItemStack(Items.BRICK))), "spectators take nothing");
        t.succeed();
    }

    /** Minecraft clears items away after five minutes. */
    @GameTest
    public void aStaffOnTheGroundDoesNotVanish(GameTestHelper t) {
        t.assertTrue(drop(t, new ItemStack(ModItems.staff(StaffTier.ADEPT))).getAge() < -30000, "a staff stays");
        t.assertTrue(drop(t, new ItemStack(Items.BRICK)).getAge() == 0, "a brick doesn't");
        t.succeed();
    }

    private static ItemStack named(StaffTier tier, String name) {
        ItemStack staff = new ItemStack(ModItems.staff(tier));
        staff.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return staff;
    }

    private static ItemEntity drop(GameTestHelper t, ItemStack stack) {
        Vec3 at = t.absoluteVec(AT);
        ItemEntity item = new ItemEntity(t.getLevel(), at.x, at.y, at.z, stack, 0, 0, 0);
        t.getLevel().addFreshEntity(item);
        return item;
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static ServerPlayer player(GameTestHelper t, GameType mode) {
        ServerPlayer player = FakePlayer.get(t.getLevel(), new GameProfile(UUID.randomUUID(), "picker"));
        player.setGameMode(mode);
        player.snapTo(t.absoluteVec(AT.add(0, 0, -1.5)));
        return player;
    }
}
