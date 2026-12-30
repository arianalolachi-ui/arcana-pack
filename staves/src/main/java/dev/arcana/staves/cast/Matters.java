package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Matter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * What a {@link Matter} does in the world. It only sets blocks of the materials mod, found by name: that mod's simulation
 * hears of them as of any other change. Without the mod there are no such blocks, and nothing happens.
 */
final class Matters {

    private static final String MOD = "arcana_materials";
    /** The materials mod fills these tags, so a new material of its is known here without more ado. */
    static final Predicate<BlockState> POWDERS = in("powders");
    static final Predicate<BlockState> LIQUIDS = in("liquids");
    /** The most blocks all spells together change in one tick, so that a fast staff can't flood the simulation. */
    private static final int MOST_PER_TICK = 160;
    /** The most one vacuum holds. */
    private static final int HOLDS = 400;
    /** Ground harder than this doesn't turn into anything: obsidian and the like. */
    private static final float TURNS = 5.0F;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static long tick = -1;
    private static int changed;

    private Matters() {
    }

    /** One turn while the bolt lives. {@code held} is what this bolt has taken in so far. */
    static void work(ServerLevel level, Entity caster, Vec3 at, Matter m, int age, List<BlockState> held) {
        if (!allowed(level, caster)) {
            return;
        }
        if (m.how() == Matter.How.SUCK) {
            suck(level, caster, at, m, held);
            return;
        }
        BlockState state = state(m.block());
        if (state == null) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (m.how() == Matter.How.SEA) {
            // The ring that this turn adds to the disc.
            double out = age * m.cells();
            double in = (age - m.every()) * m.cells();
            int span = (int) Math.ceil(Math.min(out, m.radius()));
            for (int x = -span; x <= span; x++) {
                for (int z = -span; z <= span; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d <= m.radius() && d <= out && (d > in || age <= m.every())) {
                        put(level, caster, BlockPos.containing(at).offset(x, 0, z), state);
                    }
                }
            }
            return;
        }
        for (int i = count(m.cells(), r); i > 0; i--) {
            Vec3 way = Bolt.withSpread(new Vec3(0.0, 1.0, 0.0), 360.0);
            Vec3 p = switch (m.how()) {
                case DRIP -> at.add(way.x * m.radius(), -1.0, way.z * m.radius());
                case MIST -> at.add(way.scale(m.radius() * Math.cbrt(r.nextDouble())));
                default -> at.add(way.scale(m.radius()));
            };
            put(level, caster, BlockPos.containing(p), state);
        }
    }

    /** Where the bolt ends. */
    static void end(ServerLevel level, Entity caster, Vec3 at, Matter m, List<BlockState> held) {
        if (!allowed(level, caster)) {
            return;
        }
        if (m.how() == Matter.How.SUCK) {
            List<BlockPos> room = around(at, m.radius());
            int next = 0;
            for (BlockState state : held) {
                while (next < room.size() && !put(level, caster, room.get(next++), state)) {
                    // the next place, then
                }
            }
            held.clear();
            return;
        }
        BlockState state = state(m.block());
        if (state == null) {
            return;
        }
        if (m.how() == Matter.How.TURN) {
            for (BlockPos p : around(at, m.radius())) {
                BlockState there = level.getBlockState(p);
                float hard = there.getDestroySpeed(level, p);
                if (!there.isAir() && !there.hasBlockEntity() && hard >= 0 && hard <= TURNS && !there.is(state.getBlock())
                        && level.mayInteract(caster, p) && spend()) {
                    level.setBlock(p, state, FLAGS);
                }
            }
        } else if (m.how() == Matter.How.SPLASH) {
            int left = count(m.cells(), ThreadLocalRandom.current());
            for (BlockPos p : around(at, 1.0 + Math.cbrt(m.cells()))) {
                if (left > 0 && put(level, caster, p, state)) {
                    left--;
                }
            }
        }
    }

    /** One block of a material at a place, if there is room. */
    static void leave(ServerLevel level, Entity caster, Vec3 at, String block) {
        BlockState state = state(block);
        if (state != null && allowed(level, caster)) {
            put(level, caster, BlockPos.containing(at), state);
        }
    }

    /**
     * Turns the materials that are {@code from} around a place into another, or takes them away if {@code to} is null.
     *
     * @return how many blocks it changed, at most {@code most}
     */
    static int change(ServerLevel level, Entity caster, Vec3 at, double radius, Predicate<BlockState> from, String to, int most) {
        BlockState state = to == null ? Blocks.AIR.defaultBlockState() : state(to);
        if (state == null || !allowed(level, caster)) {
            return 0;
        }
        int done = 0;
        for (BlockPos p : around(at, radius)) {
            if (done < most && level.isLoaded(p) && from.test(level.getBlockState(p))
                    && !level.getBlockState(p).is(state.getBlock()) && level.mayInteract(caster, p) && spend()) {
                level.setBlock(p, state, FLAGS);
                done++;
            }
        }
        return done;
    }

    private static Predicate<BlockState> in(String tag) {
        TagKey<Block> key = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD, tag));
        return state -> state.is(key);
    }

    /** The materials of these names. */
    static Predicate<BlockState> named(Set<String> names) {
        return state -> {
            Identifier id = state.isAir() ? null : BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return id != null && id.getNamespace().equals(MOD) && names.contains(id.getPath());
        };
    }

    private static void suck(ServerLevel level, Entity caster, Vec3 at, Matter m, List<BlockState> held) {
        Predicate<BlockState> kinds = m.block().equals("powder") ? POWDERS : LIQUIDS;
        int left = (int) m.cells();
        for (BlockPos p : around(at, m.radius())) {
            if (left == 0 || held.size() >= HOLDS) {
                return;
            }
            BlockState there = level.isLoaded(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
            if (kinds.test(there) && level.mayInteract(caster, p) && spend()) {
                held.add(there);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                left--;
            }
        }
    }

    /** Only air gives way. */
    private static boolean put(ServerLevel level, Entity caster, BlockPos p, BlockState state) {
        return level.isLoaded(p) && !level.isOutsideBuildHeight(p) && level.getBlockState(p).isAir()
                && level.mayInteract(caster, p) && spend() && level.setBlock(p, state, FLAGS);
    }

    private static boolean allowed(ServerLevel level, Entity caster) {
        if (level.getGameTime() != tick) {
            tick = level.getGameTime();
            changed = 0;
        }
        return caster instanceof Player || level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    private static boolean spend() {
        return changed++ < MOST_PER_TICK;
    }

    private static int count(double cells, ThreadLocalRandom r) {
        return (int) (cells + r.nextDouble());
    }

    /** The material's block, or null without the materials mod. */
    static BlockState state(String name) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(MOD, name))
                .map(Block::defaultBlockState).orElse(null);
    }

    /** Every place within {@code radius}, nearest first and the lower of two first. */
    private static List<BlockPos> around(Vec3 at, double radius) {
        BlockPos centre = BlockPos.containing(at);
        int span = (int) Math.ceil(radius);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-span, -span, -span), centre.offset(span, span, span))) {
            if (p.distSqr(centre) <= radius * radius) {
                out.add(p.immutable());
            }
        }
        out.sort(Comparator.<BlockPos>comparingDouble(p -> p.distSqr(centre)).thenComparingInt(BlockPos::getY));
        return out;
    }
}
