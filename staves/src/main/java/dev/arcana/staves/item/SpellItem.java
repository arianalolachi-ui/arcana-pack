package dev.arcana.staves.item;

import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.engine.SpellDef;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A loose spell: found or bought, or taken off a staff. {@link SpellStack} says which; the staff screen puts it on a staff. */
public final class SpellItem extends Item {

    public SpellItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        SpellDef def = SpellStack.spell(stack);
        return def == null ? super.getName(stack) : Component.literal(def.displayName());
    }
}
