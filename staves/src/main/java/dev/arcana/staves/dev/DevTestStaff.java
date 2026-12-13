package dev.arcana.staves.dev;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev client only: every time a player joins a world they are handed a fresh test staff, in hotbar slot 1 and
 * selected, holding every projectile spell (triggers included) in registry order, no modifiers or multicasts. So
 * each launch you can fire through all the spells in order without setting anything up.
 *
 * <p>Off outside the dev environment unless {@code -Darcana.devtools=true}. The old test staff (found by its name)
 * is taken away first, so they don't pile up; whatever was in slot 1 moves to a free slot (nothing is given if the
 * inventory is full).
 */
public final class DevTestStaff {

    private static final String NAME = "Test Staff (all spells)";
    private static final StaffTier TIER = StaffTier.CELESTIAL;

    private DevTestStaff() {
    }

    public static void init() {
        if (!FabricLoader.getInstance().isDevelopmentEnvironment() && !Boolean.getBoolean("arcana.devtools")) {
            return;
        }
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> give(handler.getPlayer()));
    }

    /** Projectile spells in registry order, clipped to the staff's slots. */
    static List<String> testRow() {
        List<String> row = new ArrayList<>();
        for (SpellDef def : Spells.all()) {
            if (def.kind() == SpellKind.PROJECTILE && row.size() < TIER.stats().capacity()) {
                row.add(def.id());
            }
        }
        return row;
    }

    private static void give(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            Component name = s.get(DataComponents.CUSTOM_NAME);
            if (name != null && NAME.equals(name.getString())) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }

        ItemStack staff = new ItemStack(ModItems.staff(TIER));
        staff.set(DataComponents.CUSTOM_NAME, Component.literal(NAME).withStyle(ChatFormatting.AQUA));
        staff.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(testRow()));

        ItemStack old = inv.getItem(0);
        if (!old.isEmpty() && inv.getFreeSlot() < 0) {
            ArcanaStaves.LOGGER.info("Dev: inventory full, no test staff given");
            return;
        }
        inv.setItem(0, staff);
        if (!old.isEmpty()) {
            inv.add(old);
        }
        inv.setSelectedSlot(0);
        player.connection.send(new ClientboundSetHeldSlotPacket(0));
        ArcanaStaves.LOGGER.info("Dev: gave {} a test staff with {}", player.getName().getString(), testRow());
    }
}
