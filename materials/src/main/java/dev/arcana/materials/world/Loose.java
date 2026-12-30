package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * What blasts and digging do with matter, whoever sets them off. As in Noita most of the ground they break is simply
 * gone, a little of it flies off loose; liquids are never destroyed, only thrown about; and what burns catches fire.
 */
public final class Loose {
    /** Share of the broken ground that ends up loose. Noita's digging spells throw only a few bits. */
    private static final float FROM_BLAST = 0.15F;
    private static final float FROM_DIGGING = 0.04F;
    /** The most loose blocks one blast throws. */
    private static final int MOST = 96;
    /** Share of a liquid in a blast that flies off, and of a powder that is left at all. */
    private static final float SPLASHES = 0.4F;
    private static final float POWDER_LEFT = 0.5F;
    /** Share of what can burn in a blast that turns to flame. It lights the rest. */
    private static final float CATCHES = 0.25F;
    /** How far things fly, in blocks. */
    private static final int THROWN = 5;
    private static final double UPWARD = 0.7;

    /** Ground at most this hard crumbles to earth, harder ground to rubble. */
    private static final float SOFT = 0.8F;
    private static final int LAMP = 14;

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private Loose() {
    }

    /** @param cell what it leaves, as in {@link Cells} */
    private record Broken(BlockPos pos, byte cell, boolean ground) {
        Material material() {
            return Cells.material(cell);
        }
    }

    /** What a block of the world leaves behind when it is broken, or null: only plain ground does. */
    public static Material of(BlockState state) {
        if (ModBlocks.materialId(state) != Material.EARTH.id() || state.is(BlockTags.MINEABLE_WITH_AXE)
                || state.is(BlockTags.MINEABLE_WITH_HOE) || state.getLightEmission() >= LAMP
                || state.getSounds().filter(BlockSoundSets.WOOD::equals).isPresent()) {
            return null;
        }
        if (state.is(BlockTags.SAND)) {
            return Material.SAND;
        }
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.getBlock().defaultDestroyTime() <= SOFT
                ? Material.LOOSE_EARTH : Material.RUBBLE;
    }

    /** From the explosion mixin: {@code breakBlocks} is the game breaking {@code blocks}. */
    public static void blast(ServerLevel level, Vec3 centre, List<BlockPos> blocks, Runnable breakBlocks) {
        RandomSource random = level.getRandom();
        List<Broken> broken = new ArrayList<>();
        int ground = 0;
        for (BlockPos pos : blocks) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (ModBlocks.isMaterial(state)) {
                broken.add(new Broken(pos.immutable(), ModBlocks.cell(state), false));
            } else if (ground < MOST && random.nextFloat() < FROM_BLAST) {
                Material left = of(state);
                if (left != null) {
                    broken.add(new Broken(pos.immutable(), left.id(), true));
                    ground++;
                }
            }
        }
        breakBlocks.run();
        // Liquids that stay come first, so nothing flies into their place.
        List<Broken> flying = new ArrayList<>();
        for (Broken b : broken) {
            if (!level.getBlockState(b.pos).isAir()) {
                continue; // it held
            }
            Material m = b.material();
            if (m.flammability() > 0 && random.nextFloat() < CATCHES) {
                put(level, b.pos, Material.FLAME);
            } else if (b.ground) {
                flying.add(b);
            } else if (m.kind() == Material.Kind.LIQUID) {
                if (random.nextFloat() < SPLASHES) {
                    flying.add(b);
                } else {
                    put(level, b.pos, b.cell);
                }
            } else if (m.kind() == Material.Kind.POWDER) {
                if (m.flammability() > 0 || random.nextFloat() < POWDER_LEFT) {
                    flying.add(b);
                }
            } else if (m.kind() == Material.Kind.GAS) {
                put(level, b.pos, b.cell);
            }
        }
        for (Broken b : flying) {
            fling(level, b.pos, Vec3.atCenterOf(b.pos).subtract(centre), THROWN, b.cell);
        }
    }

    /** From the block mixin: someone breaks a block with a digging bolt or the like. */
    public static boolean dig(ServerLevel level, BlockPos pos, BooleanSupplier breakBlock) {
        BlockState state = level.getBlockState(pos);
        if (ModBlocks.isMaterial(state)) {
            Material.Kind kind = Material.byId(ModBlocks.materialId(state)).kind();
            if (kind != Material.Kind.POWDER && kind != Material.Kind.SOLID) {
                return false; // you can't dig a hole in water
            }
            return breakBlock.getAsBoolean();
        }
        Material left = level.getRandom().nextFloat() < FROM_DIGGING ? of(state) : null;
        boolean done = breakBlock.getAsBoolean();
        if (done && left != null && level.getBlockState(pos).isAir()) {
            put(level, pos, left);
        }
        return done;
    }

    /**
     * Throws one cell of a material: it flies until something is in the way and falls from there.
     *
     * @return false if there was no room for it at all
     */
    static boolean fling(ServerLevel level, BlockPos from, Vec3 away, int far, byte cell) {
        RandomSource random = level.getRandom();
        Vec3 way = away.normalize().add(random.nextDouble() * 0.6 - 0.3, UPWARD * random.nextDouble(),
                random.nextDouble() * 0.6 - 0.3).normalize();
        BlockPos to = level.getBlockState(from).isAir() ? from : null;
        Vec3 at = Vec3.atCenterOf(from);
        int steps = 1 + random.nextInt(far);
        for (int i = 0; i < steps; i++) {
            at = at.add(way);
            BlockPos next = BlockPos.containing(at);
            if (!level.isLoaded(next) || !level.getBlockState(next).isAir()) {
                break;
            }
            to = next;
        }
        for (int up = 1; to == null && up <= far; up++) {
            to = level.getBlockState(from.above(up)).isAir() ? from.above(up) : null;
        }
        if (to != null) {
            put(level, to, cell);
        }
        return to != null;
    }

    /** Through the game's own way of setting blocks: the simulation hears about it like about any other change. */
    static void put(ServerLevel level, BlockPos pos, byte cell) {
        level.setBlock(pos, ModBlocks.state(cell), FLAGS);
    }

    static void put(ServerLevel level, BlockPos pos, Material m) {
        put(level, pos, m.id());
    }

    /** Sets fire to everything within a radius that burns: for fire bolts and the like. */
    public static int light(ServerLevel level, Vec3 centre, double radius) {
        int lit = 0;
        BlockPos middle = BlockPos.containing(centre);
        int span = Math.min(8, (int) Math.ceil(radius));
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-span, -span, -span), middle.offset(span, span, span))) {
            if (Vec3.atCenterOf(pos).distanceToSqr(centre) <= (radius + 0.5) * (radius + 0.5)
                    && Material.byId(ModBlocks.materialId(level.getBlockState(pos))).flammability() > 0) {
                put(level, pos, Material.FLAME);
                lit++;
            }
        }
        return lit;
    }
}
