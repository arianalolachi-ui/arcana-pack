package dev.arcana.world.registry;

import dev.arcana.world.ArcanaWorld;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** The things of the rest rooms. The heart and the font are items only to have a look; nobody carries them. */
public final class WorldItems {

    public static final Item LIFE_HEART = register("life_heart");
    public static final Item SPELL_FONT = register("spell_font");

    private WorldItems() {
    }

    private static Item register(String name) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaWorld.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)));
    }

    public static void init() {
    }
}
