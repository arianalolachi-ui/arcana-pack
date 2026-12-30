package dev.arcana.staves.registry;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.item.SpellItem;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents; // checked against Fabric API 0.166.2
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.UseEffects;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    private static final Map<StaffTier, StaffItem> STAFFS = new EnumMap<>(StaffTier.class);
    /** CreativeModeTabs.COMBAT is private in 26.3, so the vanilla tab is referenced by its registry key. */
    private static final ResourceKey<CreativeModeTab> COMBAT_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("combat"));

    /** Any loose spell; {@link dev.arcana.staves.component.SpellStack} says which. */
    public static final Item SPELL;

    static {
        ResourceKey<Item> spell = ResourceKey.create(Registries.ITEM, ArcanaStaves.id("spell"));
        SPELL = Registry.register(BuiltInRegistries.ITEM, spell,
                new SpellItem(new Item.Properties().stacksTo(1).setId(spell)));
        for (StaffTier tier : StaffTier.values()) {
            STAFFS.put(tier, registerStaff(tier));
        }
    }

    private ModItems() {
    }

    public static StaffItem staff(StaffTier tier) {
        return STAFFS.get(tier);
    }

    private static StaffItem registerStaff(StaffTier tier) {
        // Registration pattern from the Fabric docs for 26.2: set the id on the properties first.
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaStaves.id(tier.itemId()));
        Item.Properties props = new Item.Properties()
                .stacksTo(1)
                .rarity(rarityFor(tier))
                .component(ModComponents.STAFF_DATA, StaffData.EMPTY)
                // Holding right-click keeps firing; do not slow the player down or stop sprinting while doing it.
                // UseEffects(canSprint, interactVibrations, speedMultiplier), checked against the 26.3 jar.
                .component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1.0F))
                .setId(key);
        StaffItem item = new StaffItem(props, tier);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Rarity rarityFor(StaffTier tier) {
        return switch (tier) {
            case APPRENTICE -> Rarity.COMMON;
            case ADEPT -> Rarity.UNCOMMON;
            case MASTER -> Rarity.RARE;
            case ARCHMAGE, CELESTIAL -> Rarity.EPIC;
        };
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(COMBAT_TAB).register(output -> {
            for (StaffItem staff : STAFFS.values()) {
                output.accept(staff);
            }
        });
    }
}
