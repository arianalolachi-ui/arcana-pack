package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Puts materials into a running world, for spells, flasks and whatever else makes them. Materials go by their
 * {@link Material}; {@link ModBlocks#material} finds one by its block's name. Only air gives way, nothing is built over,
 * and what is put down moves by itself from then on.
 */
public final class Spray {
    /** The most blocks one call puts down. */
    public static final int MOST = 512;
    private static final int RADIUS = 6;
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
     * @param cells how many blocks, at most {@link #MOST}
     * @return how many there was room for
     */
    public static int place(ServerLevel level, Vec3 at, Material material, int cells) {
        BlockPos middle = BlockPos.containing(at);
        int left = Math.min(cells, MOST);
        int put = 0;
        for (BlockPos p : BALL) {
            if (put == left) {
                break;
            }
            BlockPos pos = middle.offset(p);
            if (free(level, pos)) {
                Loose.put(level, pos, material);
                put++;
            }
        }
        return put;
    }

    /**
     * Sprays a material from a point: each block flies along {@code way} until something is in the way, and falls from
     * there. For a stream, call it every tick or two with one or two blocks.
     *
     * @param spread how far off the way they stray: 0 is a line, 0.3 a narrow cone, 1 a wide one
     * @param reach  how far they fly at most, in blocks
     * @return how many there was room for
     */
    public static int spray(ServerLevel level, Vec3 from, Vec3 way, double spread, double reach, Material material, int cells) {
        RandomSource random = level.getRandom();
        Vec3 straight = way.normalize();
        int put = 0;
        for (int i = Math.min(cells, MOST); i > 0; i--) {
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
                if (!free(level, next)) {
                    // What was sprayed just before may still hang there: it flies on through that.
                    if (level.isLoaded(next) && ModBlocks.isMaterial(level.getBlockState(next))
                            && ModBlocks.of(level.getBlockState(next)).kind() == material.kind()) {
                        continue;
                    }
                    break;
                }
                last = next;
            }
            if (last != null) {
                Loose.put(level, last, material);
                put++;
            }
        }
        return put;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && !level.isOutsideBuildHeight(pos) && level.getBlockState(pos).isAir();
    }
}
