package dev.arcana.world.registry;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.gen.CursedRockBlock;
import dev.arcana.world.rest.WakingStoneBlock;
import dev.arcana.world.rest.WormCrystalBlock;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * One block per {@link Mat}. How hard they are decides what a spell gets through (Digging Bolt breaks up to 3): the
 * layers' own ground is soft, rest rooms shrug off everything we have, the rim is unbreakable.
 */
public final class WorldBlocks {

    private static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.withDefaultNamespace("building_blocks"));
    private static final float UNBREAKABLE = -1.0F;
    private static final float NEVER = 3_600_000.0F;
    private static final Map<Mat, BlockState> STATES = new EnumMap<>(Mat.class);

    static {
        STATES.put(Mat.AIR, Blocks.AIR.defaultBlockState());
        STATES.put(Mat.LID, Blocks.BARRIER.defaultBlockState());
        STATES.put(Mat.LAVA, Blocks.LAVA.defaultBlockState());
        // The one that puts out fire, washes stains off and fills flasks.
        STATES.put(Mat.WATER, ModBlocks.state(Material.WATER.id()));
        plain(Mat.DENSE, UNBREAKABLE, NEVER, 0, BlockSoundSets.DEEPSLATE);
        // Harder than anything digs, but for the spells that get through hard_rock. No blast opens it.
        register(Mat.CURSED, CursedRockBlock::new, BlockBehaviour.Properties.of().strength(50.0F, 1200.0F)
                .lightLevel(state -> 3).sound(BlockSoundSets.DEEPSLATE));
        plain(Mat.TURF, 0.5F, 0.5F, 0, BlockSoundSets.GRASS);
        plain(Mat.SOIL, 0.5F, 0.5F, 0, BlockSoundSets.GRAVEL);
        plain(Mat.DIG_EARTH, 0.8F, 1.0F, 0, BlockSoundSets.PACKED_MUD);
        plain(Mat.DIG_STONE, 1.6F, 4.0F, 0, BlockSoundSets.STONE);
        plain(Mat.DIG_SEAM, 1.6F, 4.0F, 5, BlockSoundSets.STONE);
        plain(Mat.PIT_STONE, 1.8F, 4.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.PIT_COAL, 1.2F, 2.0F, 0, BlockSoundSets.STONE);
        plain(Mat.PIT_EMBER, 1.8F, 4.0F, 7, BlockSoundSets.DEEPSLATE);
        plain(Mat.RIME_ROCK, 2.0F, 4.0F, 0, BlockSoundSets.STONE);
        plain(Mat.RIME_SNOW, 0.6F, 0.8F, 0, BlockSoundSets.SNOW);
        plain(Mat.RIME_ICE, 1.0F, 1.0F, 6, BlockSoundSets.GLASS);
        plain(Mat.HOLD_ROCK, 2.2F, 5.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.HOLD_PLATE, 3.0F, 6.0F, 0, BlockSoundSets.METAL);
        plain(Mat.HOLD_PANEL, 3.0F, 6.0F, 9, BlockSoundSets.METAL);
        plain(Mat.HOLD_LAMP, 0.8F, 0.5F, 15, BlockSoundSets.LANTERN);
        plain(Mat.WILD_SOIL, 0.8F, 1.0F, 0, BlockSoundSets.GRAVEL);
        plain(Mat.WILD_MOSS, 0.6F, 0.8F, 0, BlockSoundSets.GRASS);
        plain(Mat.WILD_BLOOM, 0.6F, 0.5F, 12, BlockSoundSets.GRASS);
        plain(Mat.WILD_TRUNK, 1.5F, 2.0F, 0, BlockSoundSets.WOOD);
        plain(Mat.WORKS_ROCK, 3.0F, 6.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.WORKS_BRASS, 3.0F, 6.0F, 0, BlockSoundSets.METAL);
        plain(Mat.WORKS_VAT, 1.5F, 2.0F, 11, BlockSoundSets.GLASS);
        // Too hard for the digging spells of the layers above.
        plain(Mat.HALL_STONE, 5.0F, 9.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.HALL_BRICK, 6.0F, 12.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.HALL_GILT, 5.0F, 9.0F, 4, BlockSoundSets.METAL);
        plain(Mat.HALL_LAMP, 2.0F, 2.0F, 15, BlockSoundSets.LANTERN);
        plain(Mat.KILN_ROCK, 5.0F, 9.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.KILN_STONE, 6.0F, 12.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.ATHANOR, UNBREAKABLE, NEVER, 12, BlockSoundSets.METAL);
        plain(Mat.WORK_GOLD, 5.0F, 9.0F, 6, BlockSoundSets.METAL);
        plain(Mat.BEAM, 1.5F, 1.5F, 0, BlockSoundSets.WOOD);
        plain(Mat.LAMP, 0.8F, 0.5F, 15, BlockSoundSets.LANTERN);
        plain(Mat.PEDESTAL, 2.0F, 6.0F, 7, BlockSoundSets.STONE);
        // Only what gets through hard_rock breaks a rest room, and acid, and the stronger guardian: the gods notice.
        plain(Mat.BRICK, 30.0F, 1200.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.TILE, 30.0F, 1200.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.REST_LAMP, 30.0F, 1200.0F, 15, BlockSoundSets.GLASS);
        register(Mat.WAKING_STONE, WakingStoneBlock::new, BlockBehaviour.Properties.of().strength(UNBREAKABLE, NEVER)
                .lightLevel(state -> 12).sound(BlockSoundSets.DEEPSLATE).noOcclusion());
        plain(Mat.LOOSE_BRICK, 2.5F, 5.0F, 0, BlockSoundSets.DEEPSLATE);
        plain(Mat.GOLD_GLYPH, UNBREAKABLE, NEVER, 9, BlockSoundSets.DEEPSLATE);
        plain(Mat.GREEN_GLYPH, UNBREAKABLE, NEVER, 9, BlockSoundSets.DEEPSLATE);
        plain(Mat.SILT, 0.5F, 0.5F, 0, BlockSoundSets.GRAVEL);
        plain(Mat.CRYSTAL_STAND, 3.0F, 6.0F, 0, BlockSoundSets.METAL);
        register(Mat.CHAIN, HangingBlock::new, thin(1.0F, BlockSoundSets.CHAIN));
        register(Mat.VINE, HangingBlock::new, thin(0.0F, BlockSoundSets.GRASS));
        statue("staff_statue", Direction.EAST, Mat.STAFF_STATUE_LOW, Mat.STAFF_STATUE_MIDDLE, Mat.STAFF_STATUE_TOP);
        statue("globe_statue", Direction.WEST, Mat.GLOBE_STATUE_LOW, Mat.GLOBE_STATUE_MIDDLE, Mat.GLOBE_STATUE_TOP);
        register(Mat.WORM_CRYSTAL, WormCrystalBlock::new, BlockBehaviour.Properties.of().strength(3.0F, 3.0F)
                .lightLevel(state -> 13).sound(BlockSoundSets.GLASS).noOcclusion());
        register(Mat.PORTAL, PortalBlock::new, BlockBehaviour.Properties.of().strength(UNBREAKABLE, NEVER)
                .lightLevel(state -> 13).noCollision());
    }

    private WorldBlocks() {
    }

    private static void statue(String name, Direction facing, Mat... parts) {
        Block block = register(name, StatueBlock::new, BlockBehaviour.Properties.of().strength(3.0F, 6.0F)
                .sound(BlockSoundSets.STONE).noOcclusion());
        for (int part = 0; part < parts.length; part++) {
            STATES.put(parts[part], block.defaultBlockState().setValue(StatueBlock.FACING, facing).setValue(StatueBlock.PART, part));
        }
    }

    private static BlockBehaviour.Properties thin(float hardness, ResourceKey<BlockSoundSet> sound) {
        return BlockBehaviour.Properties.of().strength(hardness).sound(sound).noCollision().noOcclusion();
    }

    private static void plain(Mat mat, float hardness, float blast, int light, ResourceKey<BlockSoundSet> sound) {
        register(mat, Block::new, BlockBehaviour.Properties.of().strength(hardness, blast)
                .lightLevel(state -> light).sound(sound));
    }

    private static void register(Mat mat, Function<BlockBehaviour.Properties, Block> factory,
                                 BlockBehaviour.Properties properties) {
        STATES.put(mat, register(mat.name().toLowerCase(Locale.ROOT), factory, properties).defaultBlockState());
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
                                  BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ArcanaWorld.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key,
                factory.apply(properties.setId(key).noLootTable()));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ArcanaWorld.id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey)
                .useBlockDescriptionPrefix()));
        return block;
    }

    public static BlockState state(Mat mat) {
        return STATES.get(mat);
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(TAB).register(output -> STATES.forEach((mat, state) -> {
            // Of a statue only the plinth: the rest comes with it.
            boolean above = state.hasProperty(StatueBlock.PART) && state.getValue(StatueBlock.PART) > 0;
            if (mat != Mat.AIR && mat != Mat.LID && mat != Mat.LAVA && mat != Mat.WATER && !above) {
                output.accept(state.getBlock());
            }
        }));
    }
}
