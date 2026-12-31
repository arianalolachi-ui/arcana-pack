package dev.arcana.perks.state;

import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.engine.StaffTuning;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.UnaryOperator;

/**
 * Perks that change staves: the one in hand or all that are carried, at the moment the perk is taken. As in Noita, a
 * perk for the staff in hand is wasted if whoever takes it has an empty hand. The other players don't choose the moment, so
 * theirs waits until they hold a staff.
 */
final class StaffUpgrades {

    /** Degrees between two spells that fall out of a staff. */
    private static final float SPREAD = 25.0F;

    private StaffUpgrades() {
    }

    /** Whether a perk has nothing to change yet: no staff in hand, or none carried. */
    static boolean waits(ServerPlayer player, Perk perk) {
        return perk == Perks.DEEP_WELL || perk == Perks.CONSTANT_SPELL ? held(player).isEmpty()
                : (perk == Perks.BRISK_STAVES || perk == Perks.ROOMY_STAVES) && carried(player).isEmpty();
    }

    static void change(ServerPlayer player, Perk perk) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (perk == Perks.BRISK_STAVES) {
            changeCarried(player, StaffTuning::brisk);
        } else if (perk == Perks.ROOMY_STAVES) {
            changeCarried(player, s -> StaffTuning.roomy(s, random));
        } else if (perk == Perks.DEEP_WELL || perk == Perks.CONSTANT_SPELL) {
            ItemStack staff = held(player);
            if (staff.isEmpty()) {
                player.sendOverlayMessage(Component.literal(perk.name() + " found no staff in your hand."));
            } else if (perk == Perks.DEEP_WELL) {
                StaffData before = StaffStack.data(staff);
                StaffStack.setStats(staff, StaffTuning.deepWell(StaffStack.stats(staff), random));
                drop(player, before, StaffStack.stats(staff).capacity());
                player.sendOverlayMessage(Component.literal("Deep Well changed the staff in your hand."));
            } else {
                SpellDef spell = StaffTuning.constantSpell(random);
                player.sendOverlayMessage(Component.literal(StaffStack.addAlwaysCast(staff, spell.id())
                        ? "Your staff now always casts " + spell.displayName()
                        : "Your staff can't hold another constant spell."));
            }
        }
    }

    /** The spells from this slot on no longer fit: they fall in front of the player, side by side, with the uses they had. */
    private static void drop(ServerPlayer player, StaffData row, int from) {
        List<ItemStack> out = new ArrayList<>();
        for (int slot : row.filledSlots()) {
            SpellDef spell = Spells.get(row.spells().get(slot));
            if (slot < from || spell == null) {
                continue;
            }
            ItemStack loose = SpellStack.of(spell.id());
            if (spell.limited() && row.usesLeft(slot) != spell.maxUses()) {
                loose.set(ModComponents.SPELL_USES, row.usesLeft(slot));
            }
            out.add(loose);
        }
        for (int i = 0; i < out.size(); i++) {
            SkyBeam.layAhead(player, out.get(i), SPREAD * (i - (out.size() - 1) / 2.0F));
        }
    }

    /** Orderly Staves holds for every staff anyone in the run gets hold of. Cheap to repeat. */
    static void keepOrder(ServerPlayer player) {
        for (ItemStack staff : carried(player)) {
            StaffStats stats = StaffStack.stats(staff);
            if (stats.shuffle()) {
                StaffStack.setStats(staff, stats.withShuffle(false));
            }
        }
    }

    private static void changeCarried(ServerPlayer player, UnaryOperator<StaffStats> change) {
        carried(player).forEach(staff -> StaffStack.setStats(staff, change.apply(StaffStack.stats(staff))));
    }

    private static ItemStack held(ServerPlayer player) {
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (stack.getItem() instanceof StaffItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    static List<ItemStack> carried(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<ItemStack> staves = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() instanceof StaffItem) {
                staves.add(inventory.getItem(i));
            }
        }
        return staves;
    }
}
