package dev.arcana.materials.world;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.MaterialSim;
import dev.arcana.materials.sim.Section;
import dev.arcana.materials.sim.TickBudget;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.lighting.LightEngine;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The material simulation of one dimension, and everything between it and Minecraft's chunks.
 *
 * <p>Writes go straight into the chunk sections: no neighbour updates, no per-block packets, light only where a block
 * that matters for light changes (molten rock cooling), heightmaps once a section has come to rest. Players get one
 * packet per section, at most every {@link SimSettings#resendTicks} ticks.
 *
 * <p>After every tick the grid and the world hold the same blocks, so grid sections can be dropped at any time and
 * nothing extra needs saving.
 */
public final class LevelSim implements MaterialSim.Source {
    /** Newly loaded chunks looked through for materials per tick. */
    private static final int CHUNKS_PER_TICK = 16;
    /** How often sections that hold materials but were out of range are checked again. */
    private static final int WAKE_EVERY = 10;

    private final ServerLevel level;
    private final MaterialSim sim;

    /** Blocks the game changed since the last tick (packed positions). */
    private final LongArrayList gameChanges = new LongArrayList();
    private final LongLinkedOpenHashSet newChunks = new LongLinkedOpenHashSet();
    /** Sections with materials that have not been simulated since their chunk loaded (packed section positions). */
    private final LongOpenHashSet unvisited = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Outbox> outboxes = new Long2ObjectOpenHashMap<>();
    private final LongArrayList relight = new LongArrayList();

    private double[] playerPositions = new double[0];
    private double radius;
    /** Always simulated, players near or not, by whoever asked: the current test box, or a check. */
    private final Map<String, BoundingBox> keepActive = new HashMap<>();
    private long holdUntil;

    // What the last tick did, for the stats.
    int writes;
    int sectionsSent;
    int packets;
    int cellsSent;

    private final Shocks shocks;
    private final Cold cold = new Cold();

    LevelSim(ServerLevel level) {
        this.level = level;
        this.shocks = new Shocks(level);
        this.sim = new MaterialSim(this, (int) level.getRandom().nextLong() | 1);
    }

    public MaterialSim sim() {
        return sim;
    }

    public Shocks shocks() {
        return shocks;
    }

    Cold cold() {
        return cold;
    }

    public ServerLevel level() {
        return level;
    }

    // ------------------------------------------------------------------ what the game tells us

    void blockChanged(BlockPos pos) {
        gameChanges.add(pos.asLong());
    }

    /** The chunk can be read and written from about now on. */
    void chunkAvailable(LevelChunk chunk) {
        newChunks.add(chunk.getPos().pack());
    }

    /**
     * The chunk is out of reach from now on. It may come back without ever having been unloaded, so this follows the
     * chunk's status and not the unload event; anything the grid did in between would be lost.
     */
    void chunkGone(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        newChunks.remove(pos.pack());
        for (int sy = level.getMinSectionY(); sy <= level.getMaxSectionY(); sy++) {
            long key = SectionPos.asLong(pos.x(), sy, pos.z());
            sim.unload(pos.x(), sy, pos.z());
            unvisited.remove(key);
            Outbox out = outboxes.remove(key);
            if (out != null && out.columnsChanged()) {
                updateHeightmaps(chunk, out);
            }
        }
    }

    /** Before the last save: sections that are still moving have old heightmaps. */
    void stopping() {
        for (Outbox out : outboxes.values()) {
            LevelChunk chunk = out.columnsChanged() ? chunkNow(out.sx, out.sz) : null;
            if (chunk != null) {
                updateHeightmaps(chunk, out);
            }
        }
    }

    /** Keeps an area simulated without players nearby; null for none any more. One area for each {@code who}. */
    public void keepActive(String who, BoundingBox box) {
        if (box == null) {
            keepActive.remove(who);
        } else {
            keepActive.put(who, box);
        }
    }

    /** Nothing moves for this many ticks from now. */
    public void hold(int ticks) {
        this.holdUntil = level.getGameTime() + ticks;
    }

    public boolean holding() {
        return level.getGameTime() < holdUntil;
    }

    // ------------------------------------------------------------------ one tick, in three parts

    /** Takes in what changed in the world since the last tick. */
    void readWorld(SimSettings settings) {
        List<ServerPlayer> players = level.players();
        if (playerPositions.length != players.size() * 3) {
            playerPositions = new double[players.size() * 3];
        }
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            playerPositions[i * 3] = player.getX();
            playerPositions[i * 3 + 1] = player.getY();
            playerPositions[i * 3 + 2] = player.getZ();
        }
        radius = settings.radius;
        takeNewChunks();
        takeGameChanges();
        if (!unvisited.isEmpty() && level.getGameTime() % WAKE_EVERY == 0) {
            wakeUnvisited();
        }
    }

    /** True if a call to {@link #simulate} would have something to do. */
    boolean hasWork() {
        return !sim.asleep() && !holding();
    }

    void simulate(TickBudget budget) {
        sim.tick(budget, this::isActive);
    }

    /** Puts the simulation's changes into the chunks and sends what is due to players. */
    void writeWorld(SimSettings settings) {
        writes = 0;
        sectionsSent = 0;
        packets = 0;
        cellsSent = 0;
        if (!sim.changedSections().isEmpty()) {
            for (Section s : sim.changedSections()) {
                write(s);
            }
            sim.clearChanged();
            relight();
        }
        if (!outboxes.isEmpty()) {
            send(settings.resendTicks);
        }
        if (sim.blastCount() > 0) {
            Blasts.play(level, sim);
            sim.clearBlasts();
        }
    }

    /** Sets one cell alight from outside the grid. Only between {@link #readWorld} and {@link #writeWorld}. */
    void light(BlockPos pos) {
        sim.place(pos.getX(), pos.getY(), pos.getZ(), Material.FLAME.id());
    }

    // ------------------------------------------------------------------ reading

    private boolean isActive(int sx, int sy, int sz) {
        int x = sx << 4;
        int y = sy << 4;
        int z = sz << 4;
        for (BoundingBox box : keepActive.values()) {
            if (box.intersects(x, y, z, x + 15, y + 15, z + 15)) {
                return true;
            }
        }
        for (int i = 0; i < playerPositions.length; i += 3) {
            double dx = outside(playerPositions[i], x);
            double dy = outside(playerPositions[i + 1], y);
            double dz = outside(playerPositions[i + 2], z);
            if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                return true;
            }
        }
        return false;
    }

    /** Distance from {@code at} to the 16 blocks starting at {@code from}, along one axis. */
    private static double outside(double at, int from) {
        return at < from ? from - at : Math.max(0.0, at - from - 16.0);
    }

    private LevelChunk chunkNow(int sx, int sz) {
        return level.getChunkSource().getChunkNow(sx, sz);
    }

    private boolean inHeight(int sy) {
        return sy >= level.getMinSectionY() && sy <= level.getMaxSectionY();
    }

    @Override
    public boolean load(int sx, int sy, int sz, byte[] out) {
        LevelChunk chunk = inHeight(sy) ? chunkNow(sx, sz) : null;
        if (chunk == null) {
            return false;
        }
        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
        if (section.hasOnlyAir()) {
            Arrays.fill(out, Material.AIR.id());
            return true;
        }
        // Neighbouring cells mostly hold the same block; remember the last answer.
        BlockState last = null;
        byte lastId = 0;
        for (int i = 0; i < Section.CELLS; i++) {
            BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
            if (state != last) {
                last = state;
                lastId = ModBlocks.cell(state);
            }
            out[i] = lastId;
        }
        return true;
    }

    private boolean hasMaterials(int sx, int sy, int sz) {
        LevelChunk chunk = inHeight(sy) ? chunkNow(sx, sz) : null;
        return chunk != null && hasMaterials(chunk, sy);
    }

    private boolean hasMaterials(LevelChunk chunk, int sy) {
        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
        return !section.hasOnlyAir() && section.maybeHas(ModBlocks::isMaterial);
    }

    private void takeNewChunks() {
        for (int n = 0; n < CHUNKS_PER_TICK && !newChunks.isEmpty(); n++) {
            long packed = newChunks.removeFirstLong();
            int cx = ChunkPos.getX(packed);
            int cz = ChunkPos.getZ(packed);
            LevelChunk chunk = chunkNow(cx, cz);
            if (chunk == null) {
                newChunks.add(packed); // announced a moment early; chunkGone() takes it out if it never arrives
                continue;
            }
            for (int sy = level.getMinSectionY(); sy <= level.getMaxSectionY(); sy++) {
                if (sim.trackedSections() > 0) {
                    sim.loaded(cx, sy, cz);
                }
                if (hasMaterials(chunk, sy)) {
                    unvisited.add(SectionPos.asLong(cx, sy, cz));
                }
            }
        }
    }

    private void wakeUnvisited() {
        LongIterator it = unvisited.iterator();
        while (it.hasNext()) {
            long key = it.nextLong();
            int sx = SectionPos.x(key);
            int sy = SectionPos.y(key);
            int sz = SectionPos.z(key);
            if (isActive(sx, sy, sz)) {
                it.remove();
                sim.reload(sx, sy, sz);
            }
        }
    }

    private void takeGameChanges() {
        if (gameChanges.isEmpty()) {
            return;
        }
        // Most changes happen nowhere near any material; one palette check per section settles that.
        Long2BooleanOpenHashMap matters = new Long2BooleanOpenHashMap();
        for (int i = 0; i < gameChanges.size(); i++) {
            long pos = gameChanges.getLong(i);
            int x = BlockPos.getX(pos);
            int y = BlockPos.getY(pos);
            int z = BlockPos.getZ(pos);
            long key = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
            boolean known = matters.containsKey(key);
            boolean care = known ? matters.get(key)
                    : sim.tracks(x >> 4, y >> 4, z >> 4) || materialsNear(x >> 4, y >> 4, z >> 4);
            if (!known) {
                matters.put(key, care);
            }
            LevelChunk chunk = care ? chunkNow(x >> 4, z >> 4) : null;
            if (chunk != null) {
                LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y >> 4));
                sim.worldChanged(x, y, z, ModBlocks.cell(section.getBlockState(x & 15, y & 15, z & 15)));
            }
        }
        gameChanges.clear();
    }

    private boolean materialsNear(int sx, int sy, int sz) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (hasMaterials(sx + dx, sy + dy, sz + dz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ writing

    private void write(Section s) {
        LevelChunk chunk = chunkNow(s.sx, s.sz);
        if (chunk == null || s.changedCount() == 0) {
            return;
        }
        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(s.sy));
        Outbox out = outbox(s.sx, s.sy, s.sz);
        boolean wasEmpty = section.hasOnlyAir();
        long[] bits = s.changedBits();
        section.acquire();
        try {
            for (int w = 0; w < bits.length; w++) {
                long left = bits[w];
                while (left != 0) {
                    int i = w << 6 | Long.numberOfTrailingZeros(left);
                    left &= left - 1;
                    set(section, s.sx, s.sy, s.sz, i, ModBlocks.state(s.cell(i)));
                    out.add(i);
                    writes++;
                }
            }
        } finally {
            section.release();
        }
        written(chunk, section, s.sy, wasEmpty);
    }

    private Outbox outbox(int sx, int sy, int sz) {
        return outboxes.computeIfAbsent(SectionPos.asLong(sx, sy, sz), k -> new Outbox(sx, sy, sz));
    }

    private BlockState set(LevelChunkSection section, int sx, int sy, int sz, int i, BlockState state) {
        int x = i & 15;
        int y = i >> 8;
        int z = i >> 4 & 15;
        BlockState old = section.setBlockState(x, y, z, state, false);
        if (LightEngine.hasDifferentLightProperties(old, state)) {
            relight.add(BlockPos.asLong(sx << 4 | x, sy << 4 | y, sz << 4 | z));
        }
        return old;
    }

    private void written(LevelChunk chunk, LevelChunkSection section, int sy, boolean wasEmpty) {
        boolean empty = section.hasOnlyAir();
        if (empty != wasEmpty) {
            ChunkPos pos = chunk.getPos();
            level.getChunkSource().getLightEngine().updateSectionStatus(SectionPos.of(pos.x(), sy, pos.z()), empty);
            level.getChunkSource().onSectionEmptinessChanged(pos.x(), sy, pos.z(), empty);
        }
        chunk.markUnsaved();
    }

    private void relight() {
        for (int i = 0; i < relight.size(); i++) {
            BlockPos pos = BlockPos.of(relight.getLong(i));
            LevelChunk chunk = chunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null) {
                chunk.getSkyLightSources().update(chunk, pos.getX() & 15, pos.getY(), pos.getZ() & 15);
                level.getChunkSource().getLightEngine().checkBlock(pos);
            }
        }
        relight.clear();
    }

    private void send(int every) {
        long now = level.getGameTime();
        Iterator<Outbox> it = outboxes.values().iterator();
        while (it.hasNext()) {
            Outbox out = it.next();
            if (out.due(now, every)) {
                LevelChunk chunk = chunkNow(out.sx, out.sz);
                if (chunk != null) {
                    send(out, chunk);
                }
                out.sent(now);
            } else if (out.count() == 0 && !sim.isAwake(out.sx, out.sy, out.sz)) {
                LevelChunk chunk = chunkNow(out.sx, out.sz);
                if (chunk != null && out.columnsChanged()) {
                    updateHeightmaps(chunk, out);
                }
                it.remove();
            }
        }
    }

    private void send(Outbox out, LevelChunk chunk) {
        List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
        sectionsSent++;
        cellsSent += out.count();
        if (watching.isEmpty()) {
            return;
        }
        var packet = new ClientboundSectionBlocksUpdatePacket(SectionPos.of(out.sx, out.sy, out.sz), out.positions(),
                chunk.getSection(level.getSectionIndexFromSectionY(out.sy)));
        for (ServerPlayer player : watching) {
            player.connection.send(packet);
            packets++;
        }
    }

    /** Brings the heightmaps up to date for the columns that changed in a section that has come to rest. */
    private void updateHeightmaps(LevelChunk chunk, Outbox out) {
        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(out.sy));
        int bottom = out.sy << 4;
        for (Map.Entry<Heightmap.Types, Heightmap> entry : chunk.getHeightmaps()) {
            Heightmap map = entry.getValue();
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (!out.columnChanged(x, z)) {
                        continue;
                    }
                    // Only the block at or above the recorded top can change it.
                    for (int y = Math.max(0, map.getFirstAvailable(x, z) - 1 - bottom); y < 16; y++) {
                        map.update(x, bottom + y, z, section.getBlockState(x, y, z));
                    }
                }
            }
        }
        out.columnsDone();
    }

    // ------------------------------------------------------------------ big edits by commands

    /** What a block should become; null leaves it alone. */
    @FunctionalInterface
    public interface Edit {
        BlockState at(int x, int y, int z, BlockState now);
    }

    /**
     * Changes a whole box of blocks at once, by the same direct route as the simulation. Only loaded chunks.
     *
     * @return how many blocks changed
     */
    public int edit(BoundingBox box, Edit edit) {
        return edit(box, edit, false);
    }

    /** Turns every material in a box into air. */
    public int clear(BoundingBox box) {
        BlockState air = ModBlocks.state(Material.AIR.id());
        return edit(box, (x, y, z, now) -> ModBlocks.isMaterial(now) ? air : null, true);
    }

    private int edit(BoundingBox box, Edit edit, boolean onlyWithMaterials) {
        int changed = 0;
        for (int sz = box.minZ() >> 4; sz <= box.maxZ() >> 4; sz++) {
            for (int sx = box.minX() >> 4; sx <= box.maxX() >> 4; sx++) {
                LevelChunk chunk = chunkNow(sx, sz);
                if (chunk == null) {
                    continue;
                }
                for (int sy = Math.max(box.minY() >> 4, level.getMinSectionY());
                     sy <= Math.min(box.maxY() >> 4, level.getMaxSectionY()); sy++) {
                    if (!onlyWithMaterials || hasMaterials(chunk, sy)) {
                        changed += edit(chunk, sx, sy, sz, box, edit);
                    }
                }
            }
        }
        relight();
        return changed;
    }

    private int edit(LevelChunk chunk, int sx, int sy, int sz, BoundingBox box, Edit edit) {
        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
        Outbox out = outbox(sx, sy, sz);
        boolean wasEmpty = section.hasOnlyAir();
        int changed = 0;
        for (int i = 0; i < Section.CELLS; i++) {
            int x = sx << 4 | i & 15;
            int y = sy << 4 | i >> 8;
            int z = sz << 4 | i >> 4 & 15;
            if (!box.isInside(x, y, z)) {
                continue;
            }
            BlockState now = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
            BlockState state = edit.at(x, y, z, now);
            if (state == null || state == now) {
                continue;
            }
            if (now.hasBlockEntity()) {
                chunk.removeBlockEntity(new BlockPos(x, y, z));
            }
            section.acquire();
            try {
                set(section, sx, sy, sz, i, state);
            } finally {
                section.release();
            }
            out.add(i);
            changed++;
        }
        if (changed > 0) {
            written(chunk, section, sy, wasEmpty);
            sim.reload(sx, sy, sz);
        }
        return changed;
    }
}
