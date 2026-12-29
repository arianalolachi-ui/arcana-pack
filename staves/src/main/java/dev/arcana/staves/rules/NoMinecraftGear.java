package dev.arcana.staves.rules;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Staffs are the only weapons and tools, and there is no armour, as in Noita: Minecraft's loot, in chests and anywhere
 * else, comes without them, and elytra don't carry anyone. Part of {@link MinecraftFeatures}, with the same game rule.
 *
 * <p>Only Minecraft's own loot tables are searched, so what our mods hand out is left alone, and so is what already
 * lies in a chest or an inventory.
 */
public final class NoMinecraftGear {

    /** Gear that neither wears out nor is worn: arrows, enchanted books. */
    private static final TagKey<Item> MORE = TagKey.create(Registries.ITEM, ArcanaStaves.id("minecraft_gear"));

    private NoMinecraftGear() {
    }

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, context, loot) -> {
            if (table.unwrapKey().filter(key -> MinecraftFeatures.isOut(key.identifier(), context.getLevel())).isPresent()) {
                loot.removeIf(NoMinecraftGear::isGear);
            }
        });
        EntityElytraEvents.ALLOW.register(entity -> !(entity instanceof Player player) || player.isCreative()
                || MinecraftFeatures.areOn(player));
    }

    /** Tools, weapons, shields and elytra all wear out; armour, for players or horses, is worn. */
    public static boolean isGear(ItemStack stack) {
        return MinecraftFeatures.isMinecrafts(stack.getItem())
                && (stack.has(DataComponents.MAX_DAMAGE) || stack.has(DataComponents.EQUIPPABLE) || stack.is(MORE));
    }
}
