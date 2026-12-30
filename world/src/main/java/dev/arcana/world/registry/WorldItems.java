package dev.arcana.world.registry;

import dev.arcana.world.ArcanaWorld;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** The heart and the font of the rest rooms are items only to have a look; nobody carries them. */
public final class WorldItems {

    public static final Item LIFE_HEART = register("life_heart");
    public static final Item SPELL_FONT = register("spell_font");
    /** What lies at the bottom, and wins the run when it is brought to the machine of the last chamber. */
    public static final Item QUINTESSENCE = register("quintessence");

    private WorldItems() {
    }

    private static Item register(String name) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaWorld.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)));
    }

    public static void init() {
    }
}
