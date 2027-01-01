package dev.arcana.materials.registry;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.block.IceBlock;
import dev.arcana.materials.block.LiquidBlock;
import dev.arcana.materials.block.MaterialBlock;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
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

/** The material blocks, and the mapping between block states and the simulation's material ids. */
public final class ModBlocks {
    private static final ResourceKey<CreativeModeTab> NATURAL_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("natural_blocks"));

    private static final TagKey<Block> CONDUCTS = TagKey.create(Registries.BLOCK, ArcanaMaterials.id("conducts"));

    /** Block state per cell ({@link Cells}); null for WALL and EARTH, which the simulation never writes. */
    private static final BlockState[] STATES = new BlockState[256];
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
        register("blood", Material.BLOOD, fluid().mapColor(MapColor.COLOR_RED));
        register("blight_sludge", Material.SLUDGE, fluid().mapColor(MapColor.PLANT).emissiveRendering(state -> true));
        register("acid", Material.ACID, fluid().mapColor(MapColor.COLOR_LIGHT_GREEN).emissiveRendering(state -> true));
        register("black_powder", Material.GUNPOWDER, powder().mapColor(MapColor.COLOR_GRAY));
        register("ooze", Material.SLIME, fluid().mapColor(MapColor.COLOR_PURPLE));
        register("blight_gas", Material.TOXIC_GAS, fluid().mapColor(MapColor.PLANT));
        register("acid_fumes", Material.FUMES, fluid().mapColor(MapColor.COLOR_LIGHT_GREEN));
        register("blighted_rock", Material.TAINTED_ROCK,
                base().strength(1.5F, 6.0F).sound(BlockSoundSets.STONE).mapColor(MapColor.TERRACOTTA_GREEN));
        register("loose_earth", Material.LOOSE_EARTH, powder().mapColor(MapColor.DIRT));
        register("rubble", Material.RUBBLE, powder().mapColor(MapColor.STONE));
        register("spirits", Material.SPIRITS, fluid().mapColor(MapColor.COLOR_YELLOW));
        register("venom", Material.VENOM, fluid().mapColor(MapColor.COLOR_MAGENTA).emissiveRendering(state -> true));
        register("loose_coal", Material.COAL, powder().mapColor(MapColor.COLOR_BLACK));
        register("loose_snow", Material.SNOW, powder().mapColor(MapColor.SNOW));
        // Magic: all of it shines.
        register("skipwater", Material.BLINK, fluid().mapColor(MapColor.WARPED_NYLIUM).emissiveRendering(state -> true));
        register("wrathbrew", Material.RAGE, fluid().mapColor(MapColor.NETHER).emissiveRendering(state -> true));
        register("kindred_dew", Material.CHARM, fluid().mapColor(MapColor.COLOR_PINK).emissiveRendering(state -> true));
        register("veilwater", Material.VEIL, fluid().mapColor(MapColor.ICE).emissiveRendering(state -> true));
        register("muddlebrew", Material.MUDDLE, fluid().mapColor(MapColor.COLOR_PURPLE).emissiveRendering(state -> true));
        register("quickwater", Material.HASTE, fluid().mapColor(MapColor.COLOR_YELLOW).emissiveRendering(state -> true));
        register("featherwater", Material.LIFT, fluid().mapColor(MapColor.COLOR_LIGHT_BLUE).emissiveRendering(state -> true));
        register("galewater", Material.GALE, fluid().mapColor(MapColor.EMERALD).emissiveRendering(state -> true));
        register("wardglaze", Material.WARD, fluid().mapColor(MapColor.GOLD).emissiveRendering(state -> true));
        register("glimmerwater", Material.MANA, fluid().mapColor(MapColor.DIAMOND).emissiveRendering(state -> true));
        register("mending_balm", Material.MEND, fluid().mapColor(MapColor.COLOR_LIGHT_GREEN).emissiveRendering(state -> true));
        register("wanebrew", Material.WEAK, fluid().mapColor(MapColor.COLOR_BROWN).emissiveRendering(state -> true));
        register("copper_dust", Material.COPPER, powder().mapColor(MapColor.COLOR_ORANGE));
        register("cleansing_salt", Material.PURE, powder().mapColor(MapColor.QUARTZ).emissiveRendering(state -> true));
        // Like Minecraft's ice: smooth, brittle and see-through.
        register("clear_ice", Material.ICE, ice().mapColor(MapColor.ICE).randomTicks());
        register("blood_ice", Material.BLOOD_ICE, ice().mapColor(MapColor.COLOR_RED));
        register("blight_ice", Material.SLUDGE_ICE, ice().mapColor(MapColor.PLANT).emissiveRendering(state -> true));
        register("acid_ice", Material.ACID_ICE, ice().mapColor(MapColor.COLOR_LIGHT_GREEN).emissiveRendering(state -> true));
        register("venom_ice", Material.VENOM_ICE, ice().mapColor(MapColor.COLOR_MAGENTA));
        register("ooze_ice", Material.SLIME_ICE, ice().mapColor(MapColor.COLOR_PURPLE));
        register("rimeblood", Material.RIME, fluid().mapColor(MapColor.LAPIS).emissiveRendering(state -> true));
        register("cold_mist", Material.COLD_VAPOUR, fluid().mapColor(MapColor.ICE));
        register("glue", Material.GLUE, fluid().mapColor(MapColor.QUARTZ));
        register("wet_cement", Material.CEMENT, fluid().mapColor(MapColor.STONE));
        register("set_cement", Material.CONCRETE, base().strength(1.8F, 6.0F).sound(BlockSoundSets.STONE).mapColor(MapColor.STONE));
        register("gold_dust", Material.GOLD, powder().mapColor(MapColor.GOLD));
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

    private static BlockBehaviour.Properties ice() {
        return base().strength(0.5F).friction(0.98F).sound(BlockSoundSets.GLASS).noOcclusion();
    }

    /** Liquids, gases and flames: nothing to stand on, and other blocks can be put in their place. */
    private static BlockBehaviour.Properties fluid() {
        return base().noCollision().noOcclusion().replaceable().instabreak().noSound();
    }

    private static void register(String name, Material material, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ArcanaMaterials.id(name));
        boolean liquid = material.kind() == Material.Kind.LIQUID;
        MaterialBlock block = Registry.register(BuiltInRegistries.BLOCK, key, liquid
                ? new LiquidBlock(properties.setId(key), material)
                : material.isIce() ? new IceBlock(properties.setId(key), material) : new MaterialBlock(properties.setId(key), material));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ArcanaMaterials.id(name));
        BlockItem item = Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(itemKey)));
        STATES[material.id()] = block.defaultBlockState();
        for (int fill = 1; liquid && fill < Cells.FULL; fill++) {
            STATES[Cells.of(material, fill) & 255] = block.defaultBlockState().setValue(LiquidBlock.FILL, fill);
        }
        BLOCKS.put(name, block);
        ITEMS.add(item);
    }

    /** The blocks by name, in registration order. */
    public static Map<String, MaterialBlock> all() {
        return BLOCKS;
    }

    /** The block for a cell of the grid. A material's own id is a full block of it. */
    public static BlockState state(byte cell) {
        return STATES[cell & 255];
    }

    /** What the simulation keeps for a block: its material, and how full it is. */
    public static byte cell(BlockState state) {
        return state.getBlock() instanceof LiquidBlock block ? Cells.of(block.material(), state.getValue(LiquidBlock.FILL))
                : materialId(state);
    }

    /** The material whose block has this name, such as {@code flowing_water}, or null. */
    public static Material material(String blockName) {
        MaterialBlock block = BLOCKS.get(blockName);
        return block == null ? null : block.material();
    }

    /** The name of a material's block, or null if it has none. */
    public static String name(Material material) {
        for (Map.Entry<String, MaterialBlock> e : BLOCKS.entrySet()) {
            if (e.getValue().material() == material) {
                return e.getKey();
            }
        }
        return null;
    }

    /** The material a block stands for: AIR, WALL or EARTH for what is not one of ours. */
    public static Material of(BlockState state) {
        return Material.byId(materialId(state));
    }

    public static boolean isMaterial(BlockState state) {
        return state.getBlock() instanceof MaterialBlock;
    }

    /** True for what carries electricity: metal blocks (tag {@code conducts}), Minecraft's water, and most of our liquids. */
    public static boolean conducts(BlockState state) {
        return state.getBlock() instanceof MaterialBlock block ? block.material().conducts()
                : !state.isAir() && (state.is(CONDUCTS) || state.getFluidState().is(FluidTags.WATER));
    }

    /**
     * The material the simulation sees in a block. Anything that is not air or ours is solid, whatever its shape. Full opaque
     * blocks are earth, which acid eats; glass, unbreakable blocks, blocks with contents and odd shapes are not.
     */
    public static byte materialId(BlockState state) {
        // A light that a spell carries round is no obstacle.
        if (state.isAir() || state.is(Blocks.LIGHT)) {
            return Material.AIR.id();
        }
        if (state.getBlock() instanceof MaterialBlock block) {
            return block.material().id();
        }
        if (state.is(Blocks.ICE)) {
            return Material.ICE.id(); // melts like ours
        }
        boolean earth = state.isSolidRender() && !state.hasBlockEntity() && state.getBlock().defaultDestroyTime() >= 0;
        return earth ? Material.EARTH.id() : Material.WALL.id();
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(NATURAL_TAB).register(output -> ITEMS.forEach(output::accept));
    }
}
