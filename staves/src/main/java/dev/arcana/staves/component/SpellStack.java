package dev.arcana.staves.component;

import dev.arcana.staves.engine.RowChange;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import net.minecraft.world.item.ItemStack;

/** Which spell a loose spell is and how many uses it has left, read from and written to its item stack. */
public final class SpellStack {

    private SpellStack() {
    }

    /** A new spell with all its uses. */
    public static ItemStack of(String id) {
        ItemStack stack = new ItemStack(ModItems.SPELL);
        stack.set(ModComponents.SPELL, id);
        return stack;
    }

    static ItemStack of(RowChange.Spell spell) {
        ItemStack stack = of(spell.id());
        SpellDef def = Spells.get(spell.id());
        if (def != null && spell.uses() != def.maxUses()) {
            stack.set(ModComponents.SPELL_USES, spell.uses());
        }
        return stack;
    }

    /** The spell, or null if this is something else (or a spell there no longer is). */
    public static SpellDef spell(ItemStack stack) {
        return Spells.get(stack.getOrDefault(ModComponents.SPELL, ""));
    }

    /** Uses left, or SpellDef.UNLIMITED. */
    public static int uses(ItemStack stack) {
        SpellDef def = spell(stack);
        return def == null || !def.limited() ? SpellDef.UNLIMITED : stack.getOrDefault(ModComponents.SPELL_USES, def.maxUses());
    }

    /** All its uses again. */
    public static void refresh(ItemStack stack) {
        stack.remove(ModComponents.SPELL_USES);
    }
}
