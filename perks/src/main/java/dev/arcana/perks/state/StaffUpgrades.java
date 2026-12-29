package dev.arcana.perks.state;

import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.engine.StaffTuning;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Perks that change staves: the one in hand or all that are carried, at the moment the perk is taken. As in Noita, a
 * perk for the staff in hand is wasted on an empty hand.
 */
final class StaffUpgrades {

    private StaffUpgrades() {
    }

    static void onTaken(ServerPlayer player, Perk perk) {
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
                // There are no loose spells in the game yet that could drop: they are only named.
                List<String> out = StaffStack.setStats(staff, StaffTuning.deepWell(StaffStack.stats(staff), random));
                if (!out.isEmpty()) {
                    player.sendOverlayMessage(Component.literal("No room left for " + out.stream()
                            .map(id -> Spells.get(id) == null ? id : Spells.get(id).displayName())
                            .collect(Collectors.joining(", "))));
                }
            } else {
                SpellDef spell = StaffTuning.constantSpell(random);
                player.sendOverlayMessage(Component.literal(StaffStack.addAlwaysCast(staff, spell.id())
                        ? "Your staff now always casts " + spell.displayName()
                        : "Your staff can't hold another constant spell."));
            }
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

    private static List<ItemStack> carried(ServerPlayer player) {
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
