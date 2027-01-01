package dev.arcana.world.run;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Tally;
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

    private static final Codec<Set<String>> STRINGS =
            Codec.STRING.listOf().xmap(HashSet::new, s -> s.stream().sorted().toList());

    private static final Codec<Tally> TALLY = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("ticks").forGetter(Tally::ticks), Codec.INT.fieldOf("kills").forGetter(Tally::kills),
            Codec.INT.fieldOf("lowest").forGetter(Tally::lowest), Codec.INT.fieldOf("gold").forGetter(Tally::gold)
    ).apply(i, Tally::new));

    public static final Codec<RunState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("slot", NO_RUN).forGetter(s -> s.slot),
            Codec.INT.optionalFieldOf("deepest", -1).forGetter(s -> s.deepest),
            INTS.optionalFieldOf("closed", Set.of()).forGetter(s -> s.closed),
            INTS.optionalFieldOf("prepared", Set.of()).forGetter(s -> s.prepared),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.DOUBLE).optionalFieldOf("extra_health", Map.of())
                    .forGetter(s -> s.extraHealth),
            INTS.optionalFieldOf("used", Set.of()).forGetter(s -> s.used),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, STRINGS).optionalFieldOf("healed_in", Map.of()).forGetter(s -> s.healedIn),
            UUIDUtil.CODEC_SET.optionalFieldOf("fallen", Set.of()).forGetter(s -> s.fallen),
            TALLY.optionalFieldOf("tally", Tally.NONE).forGetter(s -> s.tally),
            Codec.BOOL.optionalFieldOf("over", false).forGetter(s -> s.over),
            Codec.INT.optionalFieldOf("stage", 0).forGetter(s -> s.stage.ordinal()),
            Codec.INT.optionalFieldOf("layout", 0).forGetter(s -> s.layout),
            INTS.optionalFieldOf("crystals", Set.of()).forGetter(s -> s.crystals),
            INTS.optionalFieldOf("damaged", Set.of()).forGetter(s -> s.damaged),
            Codec.BOOL.optionalFieldOf("angry", false).forGetter(s -> s.angry),
            Codec.INT.optionalFieldOf("guardians", 0).forGetter(s -> s.guardians)
    ).apply(i, RunState::new));

    /** The data fixer type is a formality: this data has no older vanilla format to be updated from. */
    private static final SavedDataType<RunState> TYPE = new SavedDataType<>(ArcanaWorld.id("run"), RunState::new, CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** Counts up when the land of a run changes so much that one begun before can't go on. */
    private static final int LAYOUT = 1;

    private int slot = NO_RUN;
    private int layout = LAYOUT;
    private int deepest = -1;
    private final Set<Integer> closed = new HashSet<>();
    private final Set<Integer> prepared = new HashSet<>();
    /** Maximum health gained from hearts, whatever each was worth when it was taken. */
    private final Map<UUID, Double> extraHealth = new HashMap<>();
    /** Areas in which a player has had the healing for entering a new one, see {@link RunPerks}. */
    private final Map<UUID, Set<String>> healedIn = new HashMap<>();
    /** Spots of the layers that have been filled, see {@link #spot}. */
    private final Set<Integer> used = new HashSet<>();
    /** The dead, see {@link Fallen}. */
    private final Set<UUID> fallen = new HashSet<>();
    private Tally tally = Tally.NONE;
    /** Everyone was dead at once, or it is won. Only the next run changes that. */
    private boolean over;
    private Ending.Stage stage = Ending.Stage.UNTOUCHED;
    /** Rest rooms whose worm crystal is broken. */
    private final Set<Integer> crystals = new HashSet<>();
    /** Rest rooms whose walls somebody has broken, whether that made the gods angry, and how many guardians have died: {@link Gods}. */
    private final Set<Integer> damaged = new HashSet<>();
    private boolean angry;
    private int guardians;

    private RunState() {
    }

    private RunState(int slot, int deepest, Set<Integer> closed, Set<Integer> prepared, Map<UUID, Double> extraHealth,
                     Set<Integer> used, Map<UUID, Set<String>> healedIn, Set<UUID> fallen, Tally tally, boolean over,
                     int stage, int layout, Set<Integer> crystals, Set<Integer> damaged, boolean angry, int guardians) {
        this.slot = slot;
        this.deepest = deepest;
        this.closed.addAll(closed);
        this.prepared.addAll(prepared);
        this.extraHealth.putAll(extraHealth);
        this.used.addAll(used);
        healedIn.forEach((player, areas) -> this.healedIn.put(player, new HashSet<>(areas)));
        this.fallen.addAll(fallen);
        this.tally = tally;
        this.over = over;
        this.stage = Ending.Stage.values()[Math.clamp(stage, 0, Ending.Stage.values().length - 1)];
        this.layout = layout;
        this.crystals.addAll(crystals);
        this.damaged.addAll(damaged);
        this.angry = angry;
        this.guardians = guardians;
    }

    static RunState of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Which run of this world it is, from 0; {@link #NO_RUN} before the first. */
    public int slot() {
        return slot;
    }

    /** The deepest rest room of the main world anyone has reached (0 is the first), or -1. */
    public int deepest() {
        return deepest;
    }

    /** One number for a rest room of one of the run's worlds. In the main world it is the rest room's own. */
    private static int room(int world, int rest) {
        return world * 100 + rest;
    }

    public boolean isClosed(int world, int rest) {
        return closed.contains(room(world, rest));
    }

    /** Whether anyone has been in it. */
    public boolean isPrepared(int world, int rest) {
        return prepared.contains(room(world, rest));
    }

    void next() {
        slot++;
        deepest = -1;
        closed.clear();
        prepared.clear();
        extraHealth.clear();
        healedIn.clear();
        used.clear();
        fallen.clear();
        tally = Tally.NONE;
        over = false;
        stage = Ending.Stage.UNTOUCHED;
        Ending.newRun();
        layout = LAYOUT;
        crystals.clear();
        damaged.clear();
        angry = false;
        guardians = 0;
        setDirty();
    }

    /** Whether its land was made by an older version, with other rest rooms than this one expects. */
    public boolean isOutdated() {
        return slot != NO_RUN && layout != LAYOUT;
    }

    /** Whether worms are still kept out of this rest room. */
    public boolean hasCrystal(int world, int rest) {
        return !crystals.contains(room(world, rest));
    }

    /** False if it was broken before. */
    boolean breakCrystal(int world, int rest) {
        setDirty();
        return crystals.add(room(world, rest));
    }

    public boolean isDamaged(int world, int rest) {
        return damaged.contains(room(world, rest));
    }

    /** True the first time for a rest room. */
    boolean damage(int world, int rest) {
        setDirty();
        return damaged.add(room(world, rest));
    }

    public boolean isAngry() {
        return angry;
    }

    /** Somebody made peace with them. */
    void calm() {
        angry = false;
        setDirty();
    }

    void anger() {
        angry = true;
        setDirty();
    }

    /** How many guardians have been killed in this run. */
    public int guardians() {
        return guardians;
    }

    int guardianFell() {
        setDirty();
        return ++guardians;
    }

    void reached(int rest) {
        if (rest > deepest) {
            deepest = rest;
            setDirty();
        }
    }

    /** True the first time it is asked for a rest room in this run. */
    boolean prepare(int world, int rest) {
        setDirty();
        return prepared.add(room(world, rest));
    }

    private static int spot(int world, int layer, int index) {
        return world * 1_000_000 + layer * 10_000 + index;
    }

    public boolean isUsed(int world, int layer, int index) {
        return used.contains(spot(world, layer, index));
    }

    void use(int world, int layer, int index) {
        used.add(spot(world, layer, index));
        setDirty();
    }

    /** What the hearts a player has taken in this run add to their maximum health. */
    public double extraHealth(UUID player) {
        return extraHealth.getOrDefault(player, 0.0);
    }

    public void addExtraHealth(UUID player, double amount) {
        extraHealth.merge(player, amount, Double::sum);
        setDirty();
    }

    /** True the first time it is asked for a player and an area in this run. */
    boolean healIn(UUID player, String area) {
        setDirty();
        return healedIn.computeIfAbsent(player, p -> new HashSet<>()).add(area);
    }

    public boolean isFallen(UUID player) {
        return fallen.contains(player);
    }

    /** False if they were dead already. */
    boolean fall(UUID player) {
        setDirty();
        return fallen.add(player);
    }

    void wake(UUID player) {
        fallen.remove(player);
        setDirty();
    }

    public Tally tally() {
        return tally;
    }

    void count(Tally now) {
        if (!over && !now.equals(tally)) {
            tally = now;
            setDirty();
        }
    }

    /** How far the end of the run has come. */
    Ending.Stage stage() {
        return stage;
    }

    void reach(Ending.Stage now) {
        stage = now;
        setDirty();
    }

    /** Whether somebody brought it to the machine. */
    public boolean isWon() {
        return stage == Ending.Stage.WON;
    }

    /** Whether everyone in it has died, or it is won. */
    public boolean isOver() {
        return over;
    }

    void end(Tally result) {
        count(result);
        over = true;
        setDirty();
    }

    void close(int world, int rest) {
        closed.add(room(world, rest));
        setDirty();
    }
}
