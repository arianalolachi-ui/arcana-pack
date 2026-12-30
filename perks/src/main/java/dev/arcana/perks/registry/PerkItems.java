package dev.arcana.perks.registry;

import dev.arcana.perks.ArcanaPerks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Things that perks put into the world. */
public final class PerkItems {

    private static final ResourceKey<Item> SKYFALL_KEY = ResourceKey.create(Registries.ITEM, ArcanaPerks.id("skyfall_stone"));

    /** Kick it while it lies on the ground: {@link dev.arcana.perks.state.SkyBeam}. */
    public static final Item SKYFALL_STONE = Registry.register(BuiltInRegistries.ITEM, SKYFALL_KEY,
            new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC).setId(SKYFALL_KEY)));

    private PerkItems() {
    }

    public static void init() {
    }
}
