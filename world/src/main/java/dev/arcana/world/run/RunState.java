package dev.arcana.world.run;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.world.ArcanaWorld;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** How far the world's current run has got, saved with the world. The layout itself is never saved: the seed has it. */
public final class RunState extends SavedData {

    static final int NO_RUN = -1;

    private static final Codec<Set<Integer>> INTS = Codec.INT.listOf().xmap(HashSet::new, s -> s.stream().sorted().toList());

    public static final Codec<RunState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("slot", NO_RUN).forGetter(s -> s.slot),
            Codec.INT.optionalFieldOf("deepest", -1).forGetter(s -> s.deepest),
            INTS.optionalFieldOf("closed", Set.of()).forGetter(s -> s.closed),
            INTS.optionalFieldOf("prepared", Set.of()).forGetter(s -> s.prepared),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("hearts", Map.of()).forGetter(s -> s.hearts),
            INTS.optionalFieldOf("used", Set.of()).forGetter(s -> s.used)
    ).apply(i, RunState::new));

    /** The data fixer type is a formality: this data has no older vanilla format to be updated from. */
    private static final SavedDataType<RunState> TYPE = new SavedDataType<>(ArcanaWorld.id("run"), RunState::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private int slot = NO_RUN;
    private int deepest = -1;
    private final Set<Integer> closed = new HashSet<>();
    private final Set<Integer> prepared = new HashSet<>();
    private final Map<UUID, Integer> hearts = new HashMap<>();
    /** Spots of the layers that have been filled, see {@link #spot}. */
    private final Set<Integer> used = new HashSet<>();

    private RunState() {
    }

    private RunState(int slot, int deepest, Set<Integer> closed, Set<Integer> prepared, Map<UUID, Integer> hearts,
                     Set<Integer> used) {
        this.slot = slot;
        this.deepest = deepest;
        this.closed.addAll(closed);
        this.prepared.addAll(prepared);
        this.hearts.putAll(hearts);
        this.used.addAll(used);
    }

    static RunState of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Which run of this world it is, from 0; {@link #NO_RUN} before the first. */
    public int slot() {
        return slot;
    }

    /** The deepest rest room anyone has reached (0 is the first), or -1. */
    public int deepest() {
        return deepest;
    }

    public boolean isClosed(int rest) {
        return closed.contains(rest);
    }

    void next() {
        slot++;
        deepest = -1;
        closed.clear();
        prepared.clear();
        hearts.clear();
        used.clear();
        setDirty();
    }

    void reached(int rest) {
        if (rest > deepest) {
            deepest = rest;
            setDirty();
        }
    }

    /** True the first time it is asked for a rest room in this run. */
    boolean prepare(int rest) {
        setDirty();
        return prepared.add(rest);
    }

    private static int spot(int layer, int index) {
        return layer * 10_000 + index;
    }

    public boolean isUsed(int layer, int index) {
        return used.contains(spot(layer, index));
    }

    void use(int layer, int index) {
        used.add(spot(layer, index));
        setDirty();
    }

    /** How many rest-room hearts a player has taken in this run. */
    public int hearts(UUID player) {
        return hearts.getOrDefault(player, 0);
    }

    public void addHeart(UUID player) {
        hearts.merge(player, 1, Integer::sum);
        setDirty();
    }

    void close(int rest) {
        closed.add(rest);
        setDirty();
    }
}
