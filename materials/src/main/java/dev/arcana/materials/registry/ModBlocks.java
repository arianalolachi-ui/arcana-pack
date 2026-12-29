package dev.arcana.materials.registry;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.block.MaterialBlock;
import dev.arcana.materials.sim.Material;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The seven material blocks, and the mapping between block states and the simulation's material ids. */
public final class ModBlocks {
    private static final ResourceKey<CreativeModeTab> NATURAL_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("natural_blocks"));

    /** Block state per material id; null for WALL, which the simulation never writes. */
    private static final BlockState[] STATES = new BlockState[Material.values().length];
    private static final Map<String, MaterialBlock> BLOCKS = new LinkedHashMap<>();
    private static final List<Item> ITEMS = new ArrayList<>();

    static {
        register("loose_sand", Material.SAND, powder().mapColor(MapColor.SAND));
        register("flowing_water", Material.WATER, fluid().mapColor(MapColor.WATER));
        register("oil", Material.OIL, fluid().mapColor(MapColor.COLOR_BLACK));
        // Bright without lighting anything up: a light source that moves would mean light updates every tick.
        register("molten_rock", Material.LAVA, fluid().mapColor(MapColor.COLOR_ORANGE).emissiveRendering(state -> true));
        register("smoke", Material.SMOKE, fluid().mapColor(MapColor.COLOR_GRAY));
        register("steam", Material.STEAM, fluid().mapColor(MapColor.COLOR_LIGHT_GRAY));
        register("flame", Material.FLAME, fluid().mapColor(MapColor.FIRE).emissiveRendering(state -> true));
        STATES[Material.AIR.id()] = Blocks.AIR.defaultBlockState();
        STATES[Material.ROCK.id()] = Blocks.BLACKSTONE.defaultBlockState();
    }

    private ModBlocks() {
    }

    private static BlockBehaviour.Properties base() {
        return BlockBehaviour.Properties.of()
                .noLootTable()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false);
    }

    private static BlockBehaviour.Properties powder() {
        return base().strength(0.4F).sound(BlockSoundSets.SAND);
    }

    /** Liquids, gases and flames: nothing to stand on, and other blocks can be put in their place. */
    private static BlockBehaviour.Properties fluid() {
        return base().noCollision().noOcclusion().replaceable().instabreak().noSound();
    }

    private static void register(String name, Material material, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ArcanaMaterials.id(name));
        MaterialBlock block = Registry.register(BuiltInRegistries.BLOCK, key,
                new MaterialBlock(properties.setId(key), material));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ArcanaMaterials.id(name));
        BlockItem item = Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(itemKey)));
        STATES[material.id()] = block.defaultBlockState();
        BLOCKS.put(name, block);
        ITEMS.add(item);
    }

    /** The blocks by name, in registration order. */
    public static Map<String, MaterialBlock> all() {
        return BLOCKS;
    }

    public static BlockState state(byte materialId) {
        return STATES[materialId];
    }

    public static boolean isMaterial(BlockState state) {
        return state.getBlock() instanceof MaterialBlock;
    }

    /** What the simulation sees in a block. Anything that is not air or ours is a wall, whatever its shape. */
    public static byte materialId(BlockState state) {
        if (state.isAir()) {
            return Material.AIR.id();
        }
        return state.getBlock() instanceof MaterialBlock block ? block.material().id() : Material.WALL.id();
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(NATURAL_TAB).register(output -> ITEMS.forEach(output::accept));
    }
}
