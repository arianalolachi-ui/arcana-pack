package dev.arcana.staves.gametest;

import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.RowChange;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.network.SetStaffSpellsPayload;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Staffs that can only be given spells their owner carries. */
public class SpellStockGameTest {

    private static final Set<UUID> OWNERS = ConcurrentHashMap.newKeySet();

    @GameTest
    public void spellsMoveBetweenStaffAndStock(GameTestHelper t) {
        ServerPlayer player = owner(t, "spark_bolt", "bomb");
        ItemStack staff = player.getMainHandItem();
        StaffStack.setData(staff, StaffStack.data(staff).withSpells(List.of("spark_bolt", "bomb"), List.of(-1, 1)));
        t.assertTrue(SpellStock.give(player, SpellStack.of("fire_bolt")), "there is room");
        t.assertValueEqual(SpellStock.slots(player), List.of(9), "a new spell keeps clear of the hotbar");

        // The fire bolt goes where the bomb is, and the bomb comes off with the one use it has left.
        set(player, List.of("spark_bolt", "fire_bolt"), List.of(0, RowChange.LOOSE + 9));
        t.assertValueEqual(StaffStack.data(staff).spells(), List.of("spark_bolt", "fire_bolt"), "the row");
        t.assertValueEqual(stock(player), List.of("bomb 1"), "the stock");

        // Nothing out of nowhere, not twice, not from a place where it isn't.
        set(player, List.of("spark_bolt", "bomb"), List.of(0, RowChange.FRESH));
        set(player, List.of("bomb", "bomb"), List.of(RowChange.LOOSE + 9, RowChange.LOOSE + 9));
        set(player, List.of("bomb"), List.of(RowChange.LOOSE));
        t.assertValueEqual(StaffStack.data(staff).spells(), List.of("spark_bolt", "fire_bolt"), "the row after wrong changes");
        t.assertValueEqual(stock(player), List.of("bomb 1"), "the stock after wrong changes");

        set(player, List.of("", "bomb"), List.of(-1, RowChange.LOOSE + 9));
        t.assertValueEqual(StaffStack.data(staff).usesLeft(1), 1, "uses of the bomb back on the staff");
        t.assertValueEqual(Set.copyOf(stock(player)), Set.of("spark_bolt -1", "fire_bolt -1"), "both others are loose");

        SpellStock.refresh(player);
        t.assertTrue(StaffStack.data(staff).usesLeft(1) > 1, "the refresher reaches the staff");
        leave(player);
        t.succeed();
    }

    @GameTest
    public void aFullStockTakesNothingButSwaps(GameTestHelper t) {
        ServerPlayer player = owner(t, "spark_bolt");
        for (int i = 0; i < SpellStock.ROOM; i++) {
            t.assertTrue(SpellStock.give(player, SpellStack.of("bomb")), "room for number " + (i + 1));
        }
        t.assertFalse(SpellStock.give(player, SpellStack.of("bomb")), "but not for one more");
        ItemStack staff = player.getMainHandItem();
        set(player, List.of(), List.of());
        t.assertValueEqual(StaffStack.data(staff).spells(), List.of("spark_bolt"), "no room to take it off");
        set(player, List.of("bomb"), List.of(RowChange.LOOSE + 9));
        t.assertValueEqual(StaffStack.data(staff).spells(), List.of("bomb"), "a swap needs none");
        t.assertValueEqual(SpellStock.slots(player).size(), SpellStock.ROOM, "still full");
        leave(player);
        t.succeed();
    }

    private static void set(ServerPlayer player, List<String> spells, List<Integer> from) {
        SetStaffSpellsPayload.apply(player, new SetStaffSpellsPayload(spells, from));
    }

    private static List<String> stock(ServerPlayer player) {
        return SpellStock.slots(player).stream().map(player.getInventory()::getItem)
                .map(s -> SpellStack.spell(s).id() + " " + SpellStack.uses(s)).toList();
    }

    private static ServerPlayer owner(GameTestHelper t, String... spells) {
        SpellStock.ownedOnly(p -> OWNERS.contains(p.getUUID()));
        ServerPlayer player = SpellGameTest.join(t);
        OWNERS.add(player.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, StaffGameTest.staff(StaffTier.APPRENTICE, spells));
        return player;
    }

    private static void leave(ServerPlayer player) {
        OWNERS.remove(player.getUUID());
        player.level().getServer().getPlayerList().remove(player);
    }
}
