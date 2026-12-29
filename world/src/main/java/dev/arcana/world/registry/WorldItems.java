package dev.arcana.world.registry;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.rest.SpellItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.function.Function;

/** The things of the rest rooms. The heart and the font are items only to have a look; nobody carries them. */
public final class WorldItems {

    public static final Item LIFE_HEART = register("life_heart");
    public static final Item SPELL_FONT = register("spell_font");

    /** Any spell; which one is in its {@link WorldComponents#SPELL}. */
    public static final Item SPELL = register("spell", SpellItem::new);

    private WorldItems() {
    }

    private static Item register(String name) {
        return register(name, Item::new);
    }

    private static Item register(String name, Function<Item.Properties, Item> make) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaWorld.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, make.apply(new Item.Properties().setId(key).stacksTo(1)));
    }

    public static void init() {
    }
}
