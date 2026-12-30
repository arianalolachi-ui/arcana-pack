package dev.arcana.staves.component;

import dev.arcana.staves.engine.RowChange;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.item.SpellItem;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The loose spells a player carries. As in Noita there is room for {@value #ROOM}, and the staff screen moves them on and
 * off staffs. They are ordinary items in the inventory and keep clear of the hotbar while there is room elsewhere.
 */
public final class SpellStock {

    /** As many as Noita's spell bag holds. */
    public static final int ROOM = 16;

    private static final int HOTBAR = 9;
    private static final int SLOTS = 36;

    private static Predicate<Player> ownedOnly = player -> false;

    private SpellStock() {
    }

    /**
     * Where staffs can only be given spells their owner has. Everywhere else every spell is free, for trying things out; in
     * Creative always. Asked on both sides, so it may only look at what the client knows too.
     */
    public static void ownedOnly(Predicate<Player> rule) {
        ownedOnly = rule;
    }

    /** Whether this player gets any spell for nothing. */
    public static boolean free(Player player) {
        return player.hasInfiniteMaterials() || !ownedOnly.test(player);
    }

    /** Inventory slots that hold a loose spell, in the order they are shown. */
    public static List<Integer> slots(Player player) {
        return places(player.getInventory(), true);
    }

    /** Every slot with a spell in it, or every empty one; the hotbar comes last. */
    private static List<Integer> places(Inventory inventory, boolean spells) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            int slot = (i + HOTBAR) % SLOTS;
            ItemStack stack = inventory.getItem(slot);
            if (spells ? stack.getItem() instanceof SpellItem && SpellStack.spell(stack) != null : stack.isEmpty()) {
                out.add(slot);
            }
        }
        return out;
    }

    public static boolean hasRoom(Player player) {
        return slots(player).size() < ROOM && !places(player.getInventory(), false).isEmpty();
    }

    /** Gives the player a loose spell. False, and nothing happens, if there is no room for it. */
    public static boolean give(Player player, ItemStack spell) {
        if (!hasRoom(player)) {
            return false;
        }
        player.getInventory().setItem(places(player.getInventory(), false).getFirst(), spell.copy());
        return true;
    }

    /** What Noita's spell refresher does: all uses back for every spell, on staffs and loose. Mana stays as it is. */
    public static void refresh(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof StaffItem) {
                StaffStack.refreshSpells(stack);
            } else if (stack.getItem() instanceof SpellItem) {
                SpellStack.refresh(stack);
            }
        }
    }

    /**
     * Gives the staff a new row, its spells taken from the staff itself and from the player's stock ({@link RowChange}
     * says how to name them). What leaves the staff goes back into the stock. The server decides; the client does the
     * same at once, so that nobody waits for the answer.
     *
     * @return false, and nothing happens, if the change isn't allowed or there is no room for what comes off
     */
    public static boolean change(Player player, ItemStack staff, List<String> ids, List<Integer> from) {
        Inventory inventory = player.getInventory();
        StaffData data = StaffStack.data(staff);
        List<RowChange.Spell> old = new ArrayList<>();
        for (int i = 0; i < data.spells().size(); i++) {
            old.add(Spells.get(data.spells().get(i)) == null ? RowChange.Spell.NONE
                    : new RowChange.Spell(data.spells().get(i), data.usesLeft(i)));
        }
        Map<Integer, RowChange.Spell> loose = new HashMap<>();
        for (int slot : slots(player)) {
            ItemStack stack = inventory.getItem(slot);
            SpellDef def = SpellStack.spell(stack);
            loose.put(slot, new RowChange.Spell(def.id(), SpellStack.uses(stack)));
        }
        RowChange change = RowChange.of(old, loose, ids, from, StaffStack.stats(staff).capacity(), free(player));
        if (change == null) {
            return false;
        }
        // The slots that give a spell away come first: a swap needs no room.
        List<Integer> places = new ArrayList<>(change.taken());
        places.addAll(places(inventory, false));
        int back = change.returned().size();
        if (back > places.size() || back > change.taken().size() && loose.size() - change.taken().size() + back > ROOM) {
            return false;
        }
        change.taken().forEach(slot -> inventory.setItem(slot, ItemStack.EMPTY));
        for (int i = 0; i < back; i++) {
            inventory.setItem(places.get(i), SpellStack.of(change.returned().get(i)));
        }
        StaffData edited = data.withSpells(change.row().stream().map(RowChange.Spell::id).toList(),
                change.row().stream().map(RowChange.Spell::uses).toList());
        if (!data.spells().equals(edited.spells()) || !data.filledSlots().stream()
                .allMatch(slot -> data.usesLeft(slot) == edited.usesLeft(slot))) {
            StaffStack.setData(staff, edited);
            staff.set(ModComponents.EDITED, true);
        }
        return true;
    }
}
