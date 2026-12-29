package dev.arcana.world.rest;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.world.registry.WorldComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A spell as a thing to carry, bought in a shop. Putting it on a staff is up to the staff screen of the staves mod. */
public final class SpellItem extends Item {

    public SpellItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        SpellDef def = Spells.get(stack.getOrDefault(WorldComponents.SPELL, ""));
        return def == null ? super.getName(stack) : Component.literal(def.displayName());
    }
}
