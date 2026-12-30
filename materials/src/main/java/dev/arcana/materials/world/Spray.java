package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Puts materials into a running world, for spells, flasks and whatever else makes them. Materials go by their
 * {@link Material}; {@link ModBlocks#material} finds one by its block's name. Only air and part-filled cells of the same
 * liquid take anything, and what is put down moves by itself from then on.
 */
public final class Spray {
    /** The most blocks one call puts down. */
    public static final int MOST = 512;
    private static final int RADIUS = 6;
    /** A spray breaks up into about this many drops. */
    private static final int DROPS = 8;
    /** Places around a spot, nearest first and the lower of two first. */
    private static final List<BlockPos> BALL = ball();

    private Spray() {
    }

    private static List<BlockPos> ball() {
        List<BlockPos> places = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-RADIUS, -RADIUS, -RADIUS, RADIUS, RADIUS, RADIUS)) {
            if (p.distSqr(BlockPos.ZERO) <= RADIUS * RADIUS) {
                places.add(p.immutable());
            }
        }
        places.sort(Comparator.<BlockPos>comparingDouble(p -> p.distSqr(BlockPos.ZERO)).thenComparingInt(BlockPos::getY));
        return places;
    }

    /**
     * Puts down a ball of a material: a splash, a cloud, or a whole load of it.
     *
     * @param blocks how much, at most {@link #MOST}. Liquids come in eighths of a block; of the rest, half a block is a
     *               whole one every second time
     * @return how much there was room for
     */
    public static double place(ServerLevel level, Vec3 at, Material material, double blocks) {
        BlockPos middle = BlockPos.containing(at);
        int left = eighths(level.getRandom(), material, blocks);
        int all = left;
        for (BlockPos p : BALL) {
            if (left <= 0) {
                break;
            }
            left -= fill(level, middle.offset(p), material, left);
        }
        return (all - left) / (double) Cells.FULL;
    }

    /**
     * Sprays a material from a point: each drop flies along {@code way} until something is in the way, and falls from
     * there. For a stream, call it every tick or two with an eighth of a block or a few.
     *
     * @param spread how far off the way they stray: 0 is a line, 0.3 a narrow cone, 1 a wide one
     * @param reach  how far they fly at most, in blocks
     * @param blocks how much, as in {@link #place}
     * @return how much there was room for
     */
    public static double spray(ServerLevel level, Vec3 from, Vec3 way, double spread, double reach, Material material,
                               double blocks) {
        return spray(level, level.getRandom(), from, way, spread, reach, material, blocks);
    }

    /** The same with dice of your own, for a spray that has to come out the same every time. */
    public static double spray(ServerLevel level, RandomSource random, Vec3 from, Vec3 way, double spread, double reach,
                               Material material, double blocks) {
        Vec3 straight = way.normalize();
        int left = eighths(random, material, blocks);
        int drop = material.kind() == Material.Kind.LIQUID ? Math.clamp(left / DROPS, 1, Cells.FULL) : Cells.FULL;
        int put = 0;
        for (; left > 0; left -= drop) {
            Vec3 to = straight.add((random.nextDouble() * 2 - 1) * spread, (random.nextDouble() * 2 - 1) * spread,
                    (random.nextDouble() * 2 - 1) * spread).normalize().scale(0.5);
            double far = reach * (0.5 + random.nextDouble() * 0.5);
            BlockPos last = null;
            Vec3 at = from;
            for (double gone = 0; gone <= far; gone += 0.5, at = at.add(to)) {
                BlockPos next = BlockPos.containing(at);
                if (next.equals(last)) {
                    continue;
                }
                int room = room(level, next, material);
                if (room > 0) {
                    last = next;
                } else if (room < 0) {
                    break;
                }
            }
            if (last != null) {
                put += fill(level, last, material, Math.min(drop, left));
            }
        }
        return put / (double) Cells.FULL;
    }

    private static int eighths(RandomSource random, Material material, double blocks) {
        double most = Math.min(blocks, MOST);
        return material.kind() == Material.Kind.LIQUID ? (int) Math.floor(most * Cells.FULL + random.nextDouble())
                : (int) Math.floor(most + random.nextDouble()) * Cells.FULL;
    }

    /** Room for a material at a place, in eighths: 0 where something as loose is in the way, -1 at a real obstacle. */
    private static int room(ServerLevel level, BlockPos pos, Material material) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
            return -1;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return Cells.FULL;
        }
        byte cell = ModBlocks.cell(state);
        Material there = Cells.material(cell);
        return there == material ? Cells.FULL - Cells.amount(cell)
                : ModBlocks.isMaterial(state) && there.kind() != Material.Kind.SOLID && there.kind() != Material.Kind.POWDER
                ? 0 : -1;
    }

    /** Makes a place hold exactly this ({@link Cells}). */
    public static void set(ServerLevel level, BlockPos pos, byte cell) {
        Loose.put(level, pos, cell);
    }

    /** Puts up to {@code eighths} in one place, and returns how much went in. */
    private static int fill(ServerLevel level, BlockPos pos, Material material, int eighths) {
        int room = room(level, pos, material);
        if (room <= 0) {
            return 0;
        }
        int some = Math.min(room, eighths);
        Loose.put(level, pos, Cells.of(material, Cells.FULL - room + some));
        return some;
    }
}
