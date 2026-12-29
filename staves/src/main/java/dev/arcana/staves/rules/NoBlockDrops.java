package dev.arcana.staves.rules;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Terrain is matter, not loot: a destroyed block drops nothing, however it is destroyed (tool, spell, explosion,
 * falling sand landing badly). What was stored inside a container still spills out.
 *
 * <p>Most containers (chests, barrels) spill by themselves when they are removed. A shulker box instead keeps its
 * items inside its own drop, so those are taken out of the drop before it is thrown away. Experience from ores and
 * spawners is a block drop too; mixin/BlockExperienceMixin stops it.
 */
public final class NoBlockDrops {

    private NoBlockDrops() {
    }

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (drops.isEmpty() || !isBlockTable(table)) {
                return;
            }
            List<ItemStack> spilled = new ArrayList<>();
            for (ItemStack drop : drops) {
                ItemContainerContents inside = drop.get(DataComponents.CONTAINER);
                if (inside != null) {
                    inside.nonEmptyItemCopyStream().forEach(spilled::add);
                }
            }
            drops.clear();
            drops.addAll(spilled);
        });
        // A falling block that can't settle (sand landing on a torch) would turn into an item: it just breaks.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof FallingBlockEntity falling) {
                falling.dropItem = false;
            }
        });
    }

    /** Block loot tables all live under {@code blocks/}, whatever mod they come from. */
    private static boolean isBlockTable(Holder<LootTable> table) {
        return table.unwrapKey().map(key -> key.identifier().getPath().startsWith("blocks/")).orElse(false);
    }
}
