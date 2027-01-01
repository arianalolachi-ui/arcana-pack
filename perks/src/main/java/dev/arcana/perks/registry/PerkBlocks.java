package dev.arcana.perks.registry;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.altar.PerkAltarBlock;
import dev.arcana.perks.altar.RerollStoneBlock;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

/** The test altar and its reroll stone. In Noita both stand in every Holy Mountain; until ours exist, place them. */
public final class PerkBlocks {

    private static final ResourceKey<CreativeModeTab> FUNCTIONAL_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.withDefaultNamespace("functional_blocks"));

    public static final PerkAltarBlock PERK_ALTAR = register("perk_altar", PerkAltarBlock::new);
    public static final RerollStoneBlock REROLL_STONE = register("reroll_stone", RerollStoneBlock::new);

    private PerkBlocks() {
    }

    private static <B extends Block> B register(String name, Function<BlockBehaviour.Properties, B> factory) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ArcanaPerks.id(name));
        B block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(BlockBehaviour.Properties.of()
                .setId(key).strength(-1.0F, 3_600_000.0F).noLootTable().lightLevel(state -> 9)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ArcanaPerks.id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey)
                .useBlockDescriptionPrefix()));
        return block;
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(FUNCTIONAL_TAB).register(output -> {
            output.accept(PERK_ALTAR);
            output.accept(REROLL_STONE);
        });
    }
}
