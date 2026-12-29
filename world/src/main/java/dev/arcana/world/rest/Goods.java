package dev.arcana.world.rest;

import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.world.engine.StaffRoll;
import dev.arcana.world.registry.WorldComponents;
import dev.arcana.world.registry.WorldItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Makes the staffs and spells that lie in the world. */
public final class Goods {

    private Goods() {
    }

    /** A staff as found at this depth level (1 is the first layer). The staves mod's generator goes here once it exists. */
    public static ItemStack staff(long seed, int level, boolean ordered) {
        StaffRoll roll = StaffRoll.roll(seed, level, ordered);
        ItemStack stack = new ItemStack(ModItems.staff(roll.look()));
        StaffStack.setStats(stack, roll.stats());
        StaffStack.setData(stack, StaffData.EMPTY.withSpells(roll.spells()));
        StaffStack.shuffleOnce(stack);
        return stack;
    }

    public static ItemStack spell(String id) {
        ItemStack stack = new ItemStack(WorldItems.SPELL);
        stack.set(WorldComponents.SPELL, id);
        return stack;
    }

    /** One line that says what a staff is worth picking up for. */
    static Component staffLine(ItemStack staff) {
        StaffStats stats = StaffStack.stats(staff);
        return staff.getHoverName().copy().append(", " + stats.capacity() + " slots" + (stats.shuffle() ? ", shuffles" : ""));
    }
}
