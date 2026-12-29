package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModItems;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** What a staff's item stack remembers, in a real world: its own stats and spells, saving, and firing with them. */
public class StaffGameTest {

    private static final StaffStats OWN = new StaffStats(5, 80, 7, -2, 25, 1.5, 2, false, 1.1);

    @GameTest
    public void aStaffWithoutStatsOfItsOwnUsesItsTiers(GameTestHelper t) {
        for (StaffTier tier : StaffTier.values()) {
            ItemStack staff = new ItemStack(ModItems.staff(tier));
            t.assertValueEqual(StaffStack.stats(staff), tier.stats(), "stats of a plain " + tier);
        }
        t.succeed();
    }

    @GameTest
    public void ownStatsAreSavedWithTheStaff(GameTestHelper t) {
        ItemStack staff = staff(StaffTier.MASTER, "spark_bolt", "", "fire_bolt");
        StaffStack.setStats(staff, OWN);
        ItemStack loaded = saveAndLoad(t, staff);
        t.assertValueEqual(StaffStack.stats(loaded), OWN, "stats after saving");
        t.assertValueEqual(StaffStack.data(loaded), StaffStack.data(staff), "spells after saving");
        StaffStack.setStats(loaded, null);
        t.assertValueEqual(StaffStack.stats(loaded), StaffTier.MASTER.stats(), "back to the tier's stats");
        t.succeed();
    }

    @GameTest
    public void aStaffThatShrinksDropsTheSpellsThatNoLongerFit(GameTestHelper t) {
        ItemStack staff = staff(StaffTier.MASTER, "spark_bolt", "fire_bolt", "", "arcane_orb", "bomb");
        List<String> out = StaffStack.setStats(staff, OWN.withCapacity(2));
        t.assertValueEqual(out, List.of("arcane_orb", "bomb"), "what fell out");
        t.assertValueEqual(StaffStack.data(staff).spells(), List.of("spark_bolt", "fire_bolt"), "what stayed");
        t.succeed();
    }

    @GameTest
    public void aStaffFiresWithItsOwnStats(GameTestHelper t) {
        ItemStack staff = staff(StaffTier.APPRENTICE, "spark_bolt", "spark_bolt", "spark_bolt");
        StaffStack.setStats(staff, OWN);
        long now = t.getLevel().getGameTime();
        t.assertTrue(CastManager.tryFire(player(t, staff), staff), "it fires");
        StaffData after = StaffStack.data(staff);
        t.assertValueEqual(after.castSlots(), List.of(0, 1), "two spells in one cast");
        t.assertValueEqual(after.mana(), 70.0, "mana left of its own 80");
        t.assertValueEqual(after.readyTick() - now, 1L, "wait with a cast delay below zero");
        t.succeed();
    }

    @GameTest
    public void aShuffleStaffIsShuffledAndRemembersItsOrder(GameTestHelper t) {
        ItemStack staff = staff(StaffTier.CELESTIAL, "spark_bolt", "", "fire_bolt", "arcane_orb");
        t.assertValueEqual(StaffStack.nextSlot(staff), 0, "next slot of a staff that doesn't shuffle");
        StaffStack.setStats(staff, StaffTier.CELESTIAL.stats().withShuffle(true));
        t.assertTrue(StaffStack.data(staff).seed() != 0L, "it has an order");
        t.assertValueEqual(StaffStack.nextSlot(staff), -1, "it doesn't tell what comes next");
        int first = StaffStack.loadout(staff).next(StaffStack.data(staff).wandState());
        ItemStack loaded = saveAndLoad(t, staff);
        t.assertTrue(CastManager.tryFire(player(t, loaded), loaded), "it fires");
        t.assertValueEqual(StaffStack.data(loaded).castSlots(), List.of(first), "the spell its order said, after saving");
        t.succeed();
    }

    @GameTest
    public void alwaysCastSpellsAreSavedAndFireWithEveryShot(GameTestHelper t) {
        ItemStack staff = staff(StaffTier.MASTER);
        t.assertFalse(CastManager.tryFire(player(t, staff), staff), "an empty staff doesn't fire");
        t.assertFalse(StaffStack.addAlwaysCast(staff, "no_such_spell"), "unknown spells are refused");
        for (int i = 0; i < StaffStack.MAX_ALWAYS_CAST; i++) {
            t.assertTrue(StaffStack.addAlwaysCast(staff, "spark_bolt"), "always-cast spell " + i);
        }
        t.assertFalse(StaffStack.addAlwaysCast(staff, "spark_bolt"), "no more than the maximum");
        ItemStack loaded = saveAndLoad(t, staff);
        t.assertValueEqual(StaffStack.alwaysCast(loaded).size(), StaffStack.MAX_ALWAYS_CAST, "after saving");
        t.assertTrue(CastManager.tryFire(player(t, loaded), loaded), "it fires without a spell in its row");
        t.assertValueEqual(StaffStack.data(loaded).swings(), 1, "shots that fired something");
        t.assertValueEqual(StaffStack.data(loaded).mana(), StaffTier.MASTER.stats().manaMax(), "mana after a free shot");
        t.succeed();
    }

    // --- Helpers ---

    static ItemStack staff(StaffTier tier, String... spells) {
        ItemStack staff = new ItemStack(ModItems.staff(tier));
        StaffStack.setData(staff, StaffData.EMPTY.withSpells(List.of(spells)));
        return staff;
    }

    static ItemStack saveAndLoad(GameTestHelper t, ItemStack stack) {
        var ops = t.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();
    }

    static ServerPlayer player(GameTestHelper t, ItemStack held) {
        UUID id = UUID.randomUUID();
        FakePlayer player = FakePlayer.get(t.getLevel(), new GameProfile(id, "s" + id.toString().substring(0, 8)));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2.0, 1.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }
}
