package dev.arcana.world.gen;

import com.mojang.serialization.MapCodec;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.registry.WorldBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** Fills the descent's chunks from a {@link RunPlan}. All the thinking is in the engine; here blocks are only placed. */
public final class DescentGenerator extends ChunkGenerator {

    public static final MapCodec<DescentGenerator> CODEC = Biome.CODEC.fieldOf("biome")
            .xmap(DescentGenerator::new, g -> g.biome);

    /** One world of one run. */
    private record Place(int slot, int world) {
    }

    private final Holder<Biome> biome;
    /** Worlds whose layout is worked out: a few milliseconds and a few kilobytes each. {@link #keepOnly} lets go of them. */
    private final Map<Place, RunPlan> plans = new ConcurrentHashMap<>();
    private volatile long levelSeed;

    public DescentGenerator(Holder<Biome> biome) {
        super(new FixedBiomeSource(biome));
        this.biome = biome;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** Called once when the dimension is set up, before any chunk: the only place where a generator is told the seed. */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structures, RandomState random, long seed) {
        levelSeed = seed;
        plans.clear();
        return super.createState(structures, random, seed);
    }

    public RunPlan plan(int slot, int world) {
        return plans.computeIfAbsent(new Place(slot, world),
                p -> new RunPlan(Descent.worldSeed(Descent.runSeed(levelSeed, p.slot()), p.world())));
    }

    /** Forgets every layout but these. If one is needed after all it is worked out again. */
    public void keepOnly(int slot, Set<Integer> worlds) {
        plans.keySet().removeIf(p -> p.slot() != slot || !worlds.contains(p.world()));
    }

    public int plansHeld() {
        return plans.size();
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random,
                                                       StructureManager structures, WorldGenRegion region,
                                                       Set<Holder<Biome>> biomes) {
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        int slot = Descent.slotAt(z0);
        int world = Descent.worldAt(x0);
        if (slot >= 0) {
            byte[] column = plan(slot, world).column((x0 - Descent.originX(world)) >> 4, (z0 - Descent.originZ(slot)) >> 4);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int y = Descent.MIN_Y; y < Descent.MAX_Y; y++) {
                for (int dz = 0; dz < 16; dz++) {
                    for (int dx = 0; dx < 16; dx++) {
                        Mat mat = RunPlan.read(column, dx, y, dz);
                        if (mat != Mat.AIR) {
                            chunk.setBlockState(pos.set(x0 + dx, y, z0 + dz), WorldBlocks.state(mat));
                        }
                    }
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        // Nothing grows here but what the plan put down.
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return Descent.HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return Descent.MIN_Y;
    }

    @Override
    public int getMinY() {
        return Descent.MIN_Y;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState random) {
        // Only structures ask for this, and there are none.
        return new NoiseColumn(heights.getMinY(), 0);
    }

    @Override
    public void addDebugScreenInfo(BiConsumer<String, String> info, RandomState random, BlockPos pos, SamplerContext context) {
    }
}
