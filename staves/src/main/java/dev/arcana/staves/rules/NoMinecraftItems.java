package dev.arcana.staves.rules;

import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;

/**
 * What lies in Noita's chests is Noita's: wands, spells, flasks, gold. So Minecraft's own loot, wherever it is found,
 * holds none of Minecraft's items, and those that would do something in the hand don't: buckets, boats, tools, weapons
 * and armour. Elytra don't glide. The game rule of {@link MinecraftFeatures} brings all of it back; loot tables and
 * items of our own mods are left alone, and so is what a mod adds to Minecraft's loot.
 */
public final class NoMinecraftItems {

    private NoMinecraftItems() {
    }

    public static void init() {
        // What a broken block drops is NoBlockDrops' business: a shulker box spills what somebody put in it.
        LootTableEvents.MODIFY_DROPS.register((table, context, loot) -> {
            if (!NoBlockDrops.isBlockTable(table) && table.unwrapKey()
                    .filter(key -> MinecraftFeatures.isOut(key.identifier(), context.getLevel())).isPresent()) {
                loot.removeIf(stack -> MinecraftFeatures.isMinecrafts(stack.getItem()));
            }
        });
        EntityElytraEvents.ALLOW.register(entity -> !(entity instanceof Player player) || player.isCreative()
                || MinecraftFeatures.areOn(player));
    }

    /** Whether a right click with this does nothing for this player. Food, potions and books still work. */
    public static boolean areUseless(ItemStack stack, Player player) {
        return MinecraftFeatures.cannotBuildWith(stack.getItem(), player)
                && (stack.getItem() instanceof BucketItem || stack.getItem() instanceof BoatItem || isGear(stack));
    }

    /** Tools, weapons, shields and elytra all wear out; armour, for players or horses, is worn. */
    private static boolean isGear(ItemStack stack) {
        return stack.has(DataComponents.MAX_DAMAGE) || stack.has(DataComponents.EQUIPPABLE);
    }
}
