package dev.arcana.materials.sim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A falling-sand cellular automaton over blocks, in its own grid. Pure Java: the world side loads sections through
 * {@link Source}, calls {@link #tick} once per game tick and writes {@link #changedSections()} back in one go.
 *
 * <ul>
 * <li>Only cells inside a section's dirty box are visited. A cell that moves wakes the cells around it; one that
 *     cannot move is not visited again until something next to it changes.
 * <li>A <em>step</em> gives every awake section one update. At most one step starts per tick. When the tick's
 *     {@link TickBudget} runs out, the step is finished over the next ticks, so everything slows down evenly.
 * <li>Powders update every step, liquids every 2nd, gases and molten rock every 4th ({@link Material#period()}).
 * </ul>
 */
public final class MaterialSim {

    /** Where grid sections come from. */
    public interface Source {
        /**
         * Fills {@code out} with the cells ({@link Cells}) of a section (index {@link Section#index}).
         *
         * @return false if that part of the world is not loaded; the simulation then treats it as solid
         */
        boolean load(int sx, int sy, int sz, byte[] out);
    }

    /** Which sections may move now (those near a player). Others keep their state and wait. */
    public interface Area {
        Area EVERYWHERE = (sx, sy, sz) -> true;

        boolean contains(int sx, int sy, int sz);
    }

    private static final int AIR = Material.AIR.id();
    private static final int WALL = Material.WALL.id();
    private static final int WATER = Material.WATER.id();
    private static final int BLOOD = Material.BLOOD.id();
    private static final int SLUDGE = Material.SLUDGE.id();
    private static final int SLIME = Material.SLIME.id();
    private static final int GUNPOWDER = Material.GUNPOWDER.id();
    private static final int ACID = Material.ACID.id();
    private static final int EARTH = Material.EARTH.id();
    private static final int LAVA = Material.LAVA.id();
    private static final int VENOM = Material.VENOM.id();
    private static final int COAL = Material.COAL.id();
    private static final int GLUE = Material.GLUE.id();
    private static final int CEMENT = Material.CEMENT.id();
    private static final int TOXIC_GAS = Material.TOXIC_GAS.id();
    private static final int SMOKE = Material.SMOKE.id();
    private static final int STEAM = Material.STEAM.id();
    private static final int FLAME = Material.FLAME.id();

    // Properties by cell code (see Cells), flattened for the inner loop.
    private static final int EMPTY = 0;
    private static final int SOLID = 1;
    private static final int POWDER = 2;
    private static final int LIQUID = 3;
    private static final int GAS = 4;
    private static final int FIRE = 5;
    private static final int[] KIND = new int[Cells.COUNT];
    /** Material id and fill (in eighths) by cell code. A full cell's code is its material's id. */
    private static final int[] MAT = new int[KIND.length];
    private static final int[] AMOUNT = new int[KIND.length];
    private static final int[] DENSITY = new int[KIND.length];
    private static final int[] SPREAD = new int[KIND.length];
    /** By how many eighths a cell has to stand out before it runs to its neighbours: thick liquids stay in heaps. */
    private static final int[] STIFF = new int[KIND.length];
    private static final int[] FLAMMABILITY = new int[KIND.length];
    /** Update-rate class (0, 1, 2 for every 1, 2, 4 steps), or -1 for cells that never move. */
    private static final int[] RATE = new int[KIND.length];
    private static final boolean[] REACTS = new boolean[KIND.length];
    /** How many of its own updates (4 steps) a gas lasts on average. */
    private static final int[] GAS_LASTS = new int[KIND.length];

    static {
        GAS_LASTS[Material.SMOKE.id()] = 30;
        GAS_LASTS[Material.STEAM.id()] = 40;
        GAS_LASTS[Material.TOXIC_GAS.id()] = 40;
        GAS_LASTS[Material.FUMES.id()] = 40;
        GAS_LASTS[Material.COLD_VAPOUR.id()] = 25;
        for (int i = 0; i < KIND.length; i++) {
            Material m = Cells.material((byte) i);
            MAT[i] = m.id();
            AMOUNT[i] = Cells.amount((byte) i);
            KIND[i] = m.kind().ordinal();
            DENSITY[i] = m.density();
            SPREAD[i] = m.spread();
            STIFF[i] = m == Material.CEMENT ? 5 : m == Material.GLUE ? 3 : 2;
            FLAMMABILITY[i] = m.flammability();
            RATE[i] = m.moves() ? Integer.numberOfTrailingZeros(m.period()) : -1;
            REACTS[i] = Reaction.isActive(m.id());
        }
    }

    private static final int[] SIDE_X = {1, 0, -1, 0};
    private static final int[] SIDE_Z = {0, 1, 0, -1};
    private static final int[] NEXT_X = {0, 0, 1, -1, 0, 0};
    private static final int[] NEXT_Y = {1, -1, 0, 0, 0, 0};
    private static final int[] NEXT_Z = {0, 0, 0, 0, 1, -1};

    /**
     * How often, out of 256, eating a block costs acid an eighth. Without it only air would use acid up, and a level
     * pool, which touches little of it, would eat twice as much as a heap.
     */
    private static final int ACID_SPENT = 128;
    /** Liquids a flame goes out in. */
    private static final boolean[] QUENCHES = new boolean[KIND.length];
    /** What a flame melts a material into, or -1. */
    private static final int[] THAWS = new int[KIND.length];
    /** How often, out of 256 looks, a flame melts the ice beside it. Snow and ooze never withstand one. */
    private static final int ICE_MELTS = 100;

    static {
        for (Material m : Material.values()) {
            THAWS[m.id()] = m.thawed() == null ? -1 : m.thawed().id();
            QUENCHES[m.id()] = m == Material.WATER || m == Material.BLOOD || m == Material.SLUDGE || m == Material.VENOM
                    || m == Material.RIME
                    || m.isMagic() && m.flammability() == 0;
        }
    }

    // How many of their own updates (2 steps) flames last on average.
    private static final int FLAME_LASTS = 6;
    private static final int FED_FLAME_LASTS = 12;
    /** Next to coal: they stay where they are, and glow for long. */
    private static final int EMBERS_LAST = 40;
    /** How often, out of 256, glue goes up in foul gas instead of flames. */
    private static final int GLUE_FUMES = 100;
    /** One in this many steam cells turns back into water; the rest is gone. */
    private static final int STEAM_TO_WATER = 3;
    /** Burning powder cracks one in this many of the earth blocks it touches. */
    private static final int BLAST_CRACKS = 6;
    /** Blasts reported to the world per tick. Powder beyond that still goes off, only without the noise. */
    public static final int MAX_BLASTS = 32;

    /** A liquid runs at most this many cells sideways in one update, however far away the drop it found is. */
    private static final int STRIDE = 4;
    private static final int CORNER_LOOKS = 2;
    private static final int SELF = 13;
    /** Sections nobody used for this many steps are dropped; they load again from the world when needed. */
    private static final int KEEP_STEPS = 200;

    private final Source source;
    private final Map<Long, Section> sections = new HashMap<>();
    private final List<Section> awake = new ArrayList<>();
    private final List<Section> changedList = new ArrayList<>();
    /** Stands in for everything that is not loaded: solid, and never written to. */
    private final Section outside = new Section(0, 0, 0, Long.MIN_VALUE);

    private Section[] pass = new Section[64];
    private int passSize;
    private int passNext;
    private int step;
    private int random;
    private TickBudget budget = TickBudget.unlimited();
    private Area area = Area.EVERYWHERE;

    private int stepCells;
    private int lastStepCells;

    /** Where powder went off since {@link #clearBlasts()}: x, y, z of each. */
    private final int[] blasts = new int[MAX_BLASTS * 3];
    private int blastCount;

    // Where look() last looked.
    private Section at;
    private int atIndex;

    public MaterialSim(Source source, int seed) {
        this.source = source;
        this.random = seed == 0 ? 0x9E3779B9 : seed;
        Arrays.fill(outside.cells, (byte) WALL);
    }

    // ------------------------------------------------------------------ one tick

    /** Runs the simulation for one game tick, within {@code budget}, in the sections {@code area} contains. */
    public void tick(TickBudget budget, Area area) {
        this.budget = budget;
        this.area = area;
        if (!runPass()) {
            return;
        }
        beginStep(area);
        runPass();
    }

    private void beginStep(Area area) {
        step++;
        stepCells = 0;
        passSize = 0;
        passNext = 0;
        for (int i = awake.size() - 1; i >= 0; i--) {
            Section s = awake.get(i);
            if (!s.hasWork()) {
                s.listedAwake = false;
                awake.set(i, awake.getLast());
                awake.removeLast();
            } else if (area.contains(s.sx, s.sy, s.sz)) {
                if (passSize == pass.length) {
                    pass = Arrays.copyOf(pass, passSize * 2);
                }
                pass[passSize++] = s;
            }
        }
        // Bottom to top, so a column falls as one piece across section borders.
        Arrays.sort(pass, 0, passSize, Comparator.comparingInt((Section s) -> s.sy).thenComparingLong(s -> s.key));
        if (step % KEEP_STEPS == 0) {
            dropUnused();
        }
    }

    /** Carries on with the current step. Returns false if the budget ran out first. */
    private boolean runPass() {
        while (passNext < passSize) {
            Section s = pass[passNext];
            if (s != null && !update(s)) {
                return false;
            }
            pass[passNext++] = null;
        }
        if (passSize > 0) {
            lastStepCells = stepCells;
            passSize = 0;
            passNext = 0;
        } else {
            lastStepCells = 0;
        }
        return true;
    }

    private boolean update(Section s) {
        s.lastUsedStep = step;
        Section.Box b = s.rest;
        for (int c = 0; c < Section.CLASSES; c++) {
            if (s.count[c] == 0) {
                s.box[c].clear();
            } else if ((step & (1 << c) - 1) == 0) {
                b.include(s.box[c]);
                s.box[c].clear();
            }
        }
        if (b.isEmpty()) {
            return true;
        }
        int x0 = b.minX;
        int x1 = b.maxX;
        int z0 = b.minZ;
        int z1 = b.maxZ;
        int y1 = b.maxY;
        byte[] cells = s.cells;
        for (int y = b.minY; y <= y1; y++) {
            if (budget.timeSpent()) {
                b.minY = y;
                return false;
            }
            for (int z = z0; z <= z1; z++) {
                if (budget.countsSpent()) {
                    b.minY = y; // cells of this layer that already moved are marked, so redoing it is harmless
                    return false;
                }
                int i = Section.index(x0, y, z);
                for (int x = x0; x <= x1; x++, i++) {
                    int id = cells[i] & 255;
                    int rate = RATE[id];
                    if (rate < 0 || (step & (1 << rate) - 1) != 0) {
                        continue;
                    }
                    if (s.movedIn(step, i)) {
                        // It may have come from a section updated before this one in the same step. Then the box that
                        // woke it is the one being worked off now, so it has to be noted again for the next step.
                        stayAwake(s, x, y, z, id);
                        continue;
                    }
                    budget.spendCell();
                    stepCells++;
                    switch (KIND[id]) {
                        case POWDER -> powder(s, i, x, y, z, id);
                        case LIQUID -> {
                            if (!REACTS[id] || !reacts(s, i, x, y, z, id)) {
                                liquid(s, i, x, y, z, id);
                            }
                        }
                        case GAS -> gas(s, i, x, y, z, id);
                        default -> flame(s, i, x, y, z);
                    }
                }
            }
        }
        b.clear();
        return true;
    }

    // ------------------------------------------------------------------ rules

    /** Falls, sinks through liquids at half speed, and slides down slopes steeper than 45 degrees. */
    private void powder(Section s, int i, int x, int y, int z, int id) {
        int below = look(s, x, y - 1, z);
        if (gives(id, below)) {
            if (KIND[below] == LIQUID && (next() & 1) == 0) {
                stayAwake(s, x, y, z, id);
            } else {
                swap(s, i, x, y, z, id, x, y - 1, z, below);
            }
            return;
        }
        slide(s, i, x, y, z, id);
    }

    /**
     * Falls, or tops up the same liquid below it; runs down slopes; looks sideways for a place to fall; and shares with
     * emptier cells beside it until they differ by no more than an eighth, so pools end up level and puddles thin
     * (glue and cement by more: {@link #STIFF}).
     */
    private void liquid(Section s, int i, int x, int y, int z, int id) {
        int below = look(s, x, y - 1, z);
        if (gives(id, below)) {
            swap(s, i, x, y, z, id, x, y - 1, z, below);
            return;
        }
        int mat = MAT[id];
        int amount = AMOUNT[id];
        if (MAT[below] == mat && AMOUNT[below] < Cells.FULL) {
            pour(s, i, x, y, z, id, x, y - 1, z, Math.min(amount, Cells.FULL - AMOUNT[below]));
            return;
        }
        if (slide(s, i, x, y, z, id)) {
            return;
        }
        int above = look(s, x, y + 1, z);
        boolean under = MAT[above] == mat;
        int first = next() & 3;
        int spread = SPREAD[id];
        int best = spread + 1;
        int bestSide = -1;
        int level = amount - STIFF[id] + 1; // only a difference of two or more can be evened out
        int lowest = level;
        int lowestX = 0;
        int lowestZ = 0;
        for (int k = 0; k < 4; k++) {
            int side = first + k & 3;
            boolean open = true;
            for (int d = 1; d < best; d++) {
                int nx = x + SIDE_X[side] * d;
                int nz = z + SIDE_Z[side] * d;
                int there = look(s, nx, y, nz);
                int has;
                if (MAT[there] == mat) {
                    has = AMOUNT[there];
                    if (amount == 1 || under && has == Cells.FULL) {
                        break;
                    }
                    open = false; // what lies beyond is for that cell to run into
                } else if (gives(id, there)) {
                    if (open && takes(id, look(s, nx, y - 1, nz))) {
                        best = d;
                        bestSide = side;
                        break;
                    }
                    has = there == AIR ? 0 : Cells.FULL;
                } else {
                    break;
                }
                if (has < lowest) {
                    lowest = has;
                    lowestX = nx;
                    lowestZ = nz;
                }
            }
        }
        if (bestSide >= 0) {
            int run = Math.min(best, STRIDE);
            int nx = x + SIDE_X[bestSide] * run;
            int nz = z + SIDE_Z[bestSide] * run;
            swap(s, i, x, y, z, id, nx, y, nz, look(s, nx, y, nz));
            return;
        }
        if (lowest < level) {
            pour(s, i, x, y, z, id, lowestX, y, lowestZ, (amount - lowest) / 2);
            return;
        }
        // Only liquid at least as heavy presses: otherwise a layer of water under oil would never settle.
        if (KIND[above] == LIQUID && DENSITY[above] >= DENSITY[id]) {
            for (int k = 0; k < 4; k++) {
                int side = first + k & 3;
                int nx = x + SIDE_X[side];
                int nz = z + SIDE_Z[side];
                int there = look(s, nx, y, nz);
                if (gives(id, there)) {
                    swap(s, i, x, y, z, id, nx, y, nz, there);
                    return;
                }
            }
            return;
        }
        lookAroundCorners(s, i, x, y, z, id, spread);
    }

    /** Moves some eighths of a liquid into a cell that is empty or holds less of the same. */
    private void pour(Section s, int i, int x, int y, int z, int id, int nx, int ny, int nz, int some) {
        int mat = MAT[id];
        int there = look(s, nx, ny, nz);
        Section t = at;
        int j = atIndex;
        put(t, j, Cells.code(mat, (there == AIR ? 0 : AMOUNT[there]) + some));
        put(s, i, Cells.code(mat, AMOUNT[id] - some));
        t.markMoved(step, j);
        s.markMoved(step, i);
        wakeAround(t, nx & 15, ny & 15, nz & 15);
        wakeAround(s, x, y, z);
    }

    /**
     * The straight looks above miss drops that lie diagonally, which would leave water standing in a mound. Before a
     * cell on an open surface rests, it tries a few random L-shaped looks and runs towards a drop it finds.
     */
    private void lookAroundCorners(Section s, int i, int x, int y, int z, int id, int spread) {
        boolean open = false;
        for (int k = 0; k < CORNER_LOOKS; k++) {
            int r = next();
            int side = r & 3;
            int turn = side + ((r & 4) == 0 ? 1 : 3) & 3;
            int far = 1 + (r >>> 3 & 0xFFFF) % spread;
            int d = 1;
            while (d <= far && gives(id, look(s, x + SIDE_X[side] * d, y, z + SIDE_Z[side] * d))) {
                d++;
            }
            far = d - 1;
            if (far == 0) {
                continue;
            }
            open = true;
            int cx = x + SIDE_X[side] * far;
            int cz = z + SIDE_Z[side] * far;
            for (d = 1; d <= spread; d++) {
                int nx = cx + SIDE_X[turn] * d;
                int nz = cz + SIDE_Z[turn] * d;
                if (!gives(id, look(s, nx, y, nz))) {
                    break;
                }
                if (takes(id, look(s, nx, y - 1, nz))) {
                    int run = Math.min(far, STRIDE);
                    nx = x + SIDE_X[side] * run;
                    nz = z + SIDE_Z[side] * run;
                    swap(s, i, x, y, z, id, nx, y, nz, look(s, nx, y, nz));
                    return;
                }
            }
        }
        if (open && (next() & 3) != 0) {
            stayAwake(s, x, y, z, id); // a few more looks before it rests
        }
    }

    /** Moves one down and one sideways, if both cells on the way give way. */
    private boolean slide(Section s, int i, int x, int y, int z, int id) {
        int first = next() & 3;
        for (int k = 0; k < 4; k++) {
            int side = first + k & 3;
            int nx = x + SIDE_X[side];
            int nz = z + SIDE_Z[side];
            if (gives(id, look(s, nx, y, nz))) {
                int target = look(s, nx, y - 1, nz);
                if (gives(id, target)) {
                    swap(s, i, x, y, z, id, nx, y - 1, nz, target);
                    return true;
                }
            }
        }
        return false;
    }

    /** Rises, drifts, and fades away; it never sleeps, but it never lasts long either. */
    private void gas(Section s, int i, int x, int y, int z, int id) {
        int r = next();
        if ((r & 0xFFFF) % GAS_LASTS[id] == 0) {
            boolean condenses = id == STEAM && (r >>> 16 & 0xFF) % STEAM_TO_WATER == 0;
            become(s, i, x, y, z, condenses ? WATER : AIR);
            return;
        }
        if (look(s, x, y + 1, z) == AIR) {
            drift(s, i, x, y, z, id, x, y + 1, z);
            return;
        }
        int side = r >>> 24 & 3;
        int nx = x + SIDE_X[side];
        int nz = z + SIDE_Z[side];
        if (look(s, nx, y, nz) == AIR) {
            boolean up = look(s, nx, y + 1, nz) == AIR;
            drift(s, i, x, y, z, id, nx, up ? y + 1 : y, nz);
            return;
        }
        stayAwake(s, x, y, z, id);
    }

    /** Moves gas or flame into air. Out of the simulated area it is gone, or it would hang there without fading. */
    private void drift(Section s, int i, int x, int y, int z, int id, int nx, int ny, int nz) {
        if (((nx | ny | nz) & ~15) != 0 && !area.contains(s.sx + (nx >> 4), s.sy + (ny >> 4), s.sz + (nz >> 4))) {
            become(s, i, x, y, z, AIR);
        } else {
            swap(s, i, x, y, z, id, nx, ny, nz, AIR);
        }
    }

    /** Lights what burns next to it, dies in wet things, flickers upwards and burns out, sometimes into smoke. */
    private void flame(Section s, int i, int x, int y, int z) {
        boolean fed = false;
        boolean embers = false;
        for (int n = 0; n < 6; n++) {
            int other = MAT[look(s, x + NEXT_X[n], y + NEXT_Y[n], z + NEXT_Z[n])];
            if (QUENCHES[other]) {
                become(s, i, x, y, z, other != SLUDGE && other != VENOM && (next() & 3) == 0 ? STEAM : AIR);
                return;
            }
            if (other == SLIME || THAWS[other] >= 0 && (KIND[other] == POWDER || (next() >>> 8 & 255) < ICE_MELTS)) {
                look(s, x + NEXT_X[n], y + NEXT_Y[n], z + NEXT_Z[n]);
                become(at, atIndex, x + NEXT_X[n] & 15, y + NEXT_Y[n] & 15, z + NEXT_Z[n] & 15,
                        other == SLIME ? AIR : THAWS[other]);
                become(s, i, x, y, z, AIR);
                return;
            }
            if (FLAMMABILITY[other] > 0) {
                fed = true;
                embers |= other == COAL;
                ignite(s, x + NEXT_X[n], y + NEXT_Y[n], z + NEXT_Z[n], other);
            }
        }
        int r = next();
        if ((r & 0xFFFF) % (embers ? EMBERS_LAST : fed ? FED_FLAME_LASTS : FLAME_LASTS) == 0) {
            become(s, i, x, y, z, (r >>> 16 & 1) == 0 ? SMOKE : AIR);
        } else if (!embers && (r >>> 17 & 1) == 0 && look(s, x, y + 1, z) == AIR) {
            drift(s, i, x, y, z, FLAME, x, y + 1, z);
        } else {
            stayAwake(s, x, y, z, FLAME);
        }
    }

    /**
     * Goes through the neighbours for a {@link Reaction}; molten rock also lights what burns. A cell that could still
     * react stays awake.
     *
     * @return true if the cell itself became something else
     */
    private boolean reacts(Section s, int i, int x, int y, int z, int id) {
        boolean stay = false;
        int mat = MAT[id];
        if (mat == CEMENT && takes(id, look(s, x, y - 1, z))) {
            return false; // not while it falls
        }
        for (int n = 0; n < 6; n++) {
            int nx = x + NEXT_X[n];
            int ny = y + NEXT_Y[n];
            int nz = z + NEXT_Z[n];
            int cell = look(s, nx, ny, nz);
            int other = MAT[cell];
            Reaction reaction = Reaction.of(mat, other);
            if (reaction == null) {
                if (mat == LAVA && FLAMMABILITY[other] > 0 && !ignite(s, nx, ny, nz, other)) {
                    stay = true;
                }
                continue;
            }
            if ((next() >>> 8 & 1023) >= reaction.chance()) {
                stay = true;
                continue;
            }
            // Each side turns only as far as there is enough of the other: a film doesn't use up a whole block.
            boolean turns = share(AMOUNT[cell]);
            if (reaction.otherTo().id() != other && share(AMOUNT[id])) {
                become(at, atIndex, nx & 15, ny & 15, nz & 15, turned(cell, reaction.otherTo().id()));
                if (mat == ACID && reaction.activeTo() == Material.ACID && turns && (next() >>> 8 & 255) < ACID_SPENT) {
                    become(s, i, x, y, z, AMOUNT[id] == 1 ? AIR : Cells.code(ACID, AMOUNT[id] - 1));
                    return true;
                }
            }
            if (reaction.activeTo().id() != mat && turns) {
                become(s, i, x, y, z, turned(id, reaction.activeTo().id()));
                return true;
            }
            stay = true;
        }
        if (stay) {
            stayAwake(s, x, y, z, id);
        }
        return false;
    }

    /** True as often as a cell this full would be full if what is in it only came in whole blocks. */
    private boolean share(int amount) {
        return amount == Cells.FULL || (next() >>> 8 & Cells.FULL - 1) < amount;
    }

    /** What a cell becomes when it turns into another material: liquids keep their amount, the rest comes in blocks. */
    private int turned(int cell, int to) {
        if (AMOUNT[cell] == Cells.FULL) {
            return to;
        }
        return KIND[to] == LIQUID ? Cells.code(to, AMOUNT[cell]) : share(AMOUNT[cell]) ? to : AIR;
    }

    private boolean ignite(Section s, int x, int y, int z, int fuel) {
        if ((next() >>> 8) % 100 >= FLAMMABILITY[fuel]) {
            return false;
        }
        look(s, x, y, z);
        become(at, atIndex, x & 15, y & 15, z & 15, fuel == GLUE && (next() >>> 8 & 255) < GLUE_FUMES ? TOXIC_GAS : FLAME);
        if (fuel == GUNPOWDER) {
            blast(s, x, y, z);
        }
        return true;
    }

    /** A cell of powder went off: cracks some of the earth around it, and tells the world. */
    private void blast(Section s, int x, int y, int z) {
        for (int n = 0; n < 6; n++) {
            int nx = x + NEXT_X[n];
            int ny = y + NEXT_Y[n];
            int nz = z + NEXT_Z[n];
            if (look(s, nx, ny, nz) == EARTH && (next() >>> 8 & 0xFFFF) % BLAST_CRACKS == 0) {
                become(at, atIndex, nx & 15, ny & 15, nz & 15, AIR);
            }
        }
        if (blastCount < MAX_BLASTS) {
            blasts[blastCount * 3] = (s.sx << 4) + x;
            blasts[blastCount * 3 + 1] = (s.sy << 4) + y;
            blasts[blastCount * 3 + 2] = (s.sz << 4) + z;
            blastCount++;
        }
    }

    /** Turns a cell of {@code s} into something else where it is. */
    private void become(Section s, int i, int x, int y, int z, int id) {
        put(s, i, id);
        s.markMoved(step, i);
        wakeAround(s, x, y, z);
    }

    /** True if a powder or liquid {@code id} can take the place of {@code other}. */
    private static boolean gives(int id, int other) {
        int kind = KIND[other];
        return kind == EMPTY || kind >= GAS || kind == LIQUID && DENSITY[other] < DENSITY[id];
    }

    /** True if a liquid can go down there: like {@link #gives}, or it is the same and not full yet. */
    private static boolean takes(int id, int other) {
        return gives(id, other) || MAT[other] == MAT[id] && AMOUNT[other] < Cells.FULL;
    }

    private int next() {
        int r = random;
        r ^= r << 13;
        r ^= r >>> 17;
        r ^= r << 5;
        random = r;
        return r;
    }

    // ------------------------------------------------------------------ grid access

    /** The cell at coordinates relative to {@code s} (up to one section away); remembers where it was. */
    private int look(Section s, int x, int y, int z) {
        if (((x | y | z) & ~15) == 0) {
            at = s;
        } else {
            at = near(s, x >> 4, y >> 4, z >> 4);
        }
        atIndex = Section.index(x & 15, y & 15, z & 15);
        return at.cells[atIndex] & 255;
    }

    private Section near(Section s, int dx, int dy, int dz) {
        int n = SELF + dx + dz * 3 + dy * 9;
        Section found = s.near[n];
        if (found == null) {
            found = n == SELF ? s : sectionOrOutside(s.sx + dx, s.sy + dy, s.sz + dz);
            s.near[n] = found;
        }
        return found;
    }

    private Section sectionOrOutside(int sx, int sy, int sz) {
        long key = key(sx, sy, sz);
        Section s = sections.get(key);
        if (s != null) {
            return s;
        }
        s = new Section(sx, sy, sz, key);
        if (!source.load(sx, sy, sz, s.cells)) {
            return outside;
        }
        recount(s);
        s.lastUsedStep = step;
        sections.put(key, s);
        return s;
    }

    private static void recount(Section s) {
        Arrays.fill(s.count, 0);
        for (byte cell : s.cells) {
            int id = cell & 255;
            if (RATE[id] >= 0) {
                s.count[RATE[id]]++;
            }
        }
    }

    /** Trades places and wakes both surroundings. (nx, ny, nz) is relative to {@code s}, like in {@link #look}. */
    private void swap(Section s, int i, int x, int y, int z, int id, int nx, int ny, int nz, int other) {
        look(s, nx, ny, nz);
        Section t = at;
        int j = atIndex;
        put(t, j, id);
        put(s, i, other);
        t.markMoved(step, j);
        if (other != AIR) {
            s.markMoved(step, i);
        }
        wakeAround(t, nx & 15, ny & 15, nz & 15);
        wakeAround(s, x, y, z);
    }

    /** Changes one cell and notes it for the world. */
    private void put(Section s, int i, int id) {
        int old = s.cells[i] & 255;
        if (old == id) {
            return;
        }
        s.trackChanges();
        store(s, i, old, id);
        budget.spendWrites(s.markChanged(i, (byte) id));
        if (!s.listedChanged) {
            s.listedChanged = true;
            changedList.add(s);
        }
    }

    private static void store(Section s, int i, int old, int id) {
        if (RATE[old] >= 0) {
            s.count[RATE[old]]--;
        }
        if (RATE[id] >= 0) {
            s.count[RATE[id]]++;
        }
        s.cells[i] = (byte) id;
    }

    // ------------------------------------------------------------------ waking

    private void stayAwake(Section s, int x, int y, int z, int id) {
        s.box[RATE[id]].include(x, y, z, x, y, z);
        listAwake(s);
    }

    private void wakeAround(Section s, int x, int y, int z) {
        if (x > 0 && x < 15 && y > 0 && y < 15 && z > 0 && z < 15) {
            wakeBox(s, x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
            return;
        }
        for (int dy = y - 1 >> 4; dy <= y + 1 >> 4; dy++) {
            for (int dz = z - 1 >> 4; dz <= z + 1 >> 4; dz++) {
                for (int dx = x - 1 >> 4; dx <= x + 1 >> 4; dx++) {
                    Section n = near(s, dx, dy, dz);
                    wakeBox(n, Math.max(x - 1 - dx * 16, 0), Math.max(y - 1 - dy * 16, 0), Math.max(z - 1 - dz * 16, 0),
                            Math.min(x + 1 - dx * 16, 15), Math.min(y + 1 - dy * 16, 15), Math.min(z + 1 - dz * 16, 15));
                }
            }
        }
    }

    private void wakeBox(Section s, int x0, int y0, int z0, int x1, int y1, int z1) {
        boolean any = false;
        for (int c = 0; c < Section.CLASSES; c++) {
            if (s.count[c] > 0) {
                s.box[c].include(x0, y0, z0, x1, y1, z1);
                any = true;
            }
        }
        if (any) {
            listAwake(s);
        }
    }

    private void listAwake(Section s) {
        if (!s.listedAwake) {
            s.listedAwake = true;
            awake.add(s);
        }
    }

    // ------------------------------------------------------------------ the world side

    /** How many cells of powder went off since {@link #clearBlasts()}, at most {@link #MAX_BLASTS}. */
    public int blastCount() {
        return blastCount;
    }

    /** One coordinate of a blast: {@code axis} 0 is x, 1 is y, 2 is z. */
    public int blast(int n, int axis) {
        return blasts[n * 3 + axis];
    }

    public void clearBlasts() {
        blastCount = 0;
    }

    /**
     * The world changed a cell by itself (a player, an explosion, a command). Updates the grid and wakes what is
     * around; the world already has the block, so nothing is written back.
     */
    public void worldChanged(int x, int y, int z, byte id) {
        Section s = sectionOrOutside(x >> 4, y >> 4, z >> 4);
        if (s == outside) {
            return;
        }
        int i = Section.index(x & 15, y & 15, z & 15);
        store(s, i, s.cells[i] & 255, id & 255);
        wakeAround(s, x & 15, y & 15, z & 15);
    }

    /** Puts a material into the grid as if the simulation had done it: it is written to the world with the rest. */
    public void place(int x, int y, int z, byte id) {
        Section s = sectionOrOutside(x >> 4, y >> 4, z >> 4);
        if (s == outside) {
            return;
        }
        put(s, Section.index(x & 15, y & 15, z & 15), id & 255);
        wakeAround(s, x & 15, y & 15, z & 15);
    }

    /** Reads a section from the world again and wakes everything in and next to it. Unwritten changes are lost. */
    public void reload(int sx, int sy, int sz) {
        Section s = sectionOrOutside(sx, sy, sz);
        if (s == outside) {
            return;
        }
        if (!source.load(sx, sy, sz, s.cells)) {
            unload(sx, sy, sz);
            return;
        }
        s.clearChanged();
        recount(s);
        // The whole section, and the layer of cells of each neighbour that touches it.
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    wakeBox(near(s, dx, dy, dz), dx < 0 ? 15 : 0, dy < 0 ? 15 : 0, dz < 0 ? 15 : 0,
                            dx > 0 ? 0 : 15, dy > 0 ? 0 : 15, dz > 0 ? 0 : 15);
                }
            }
        }
    }

    /** A part of the world went away. What was in it is already saved with the world. */
    public void unload(int sx, int sy, int sz) {
        Section s = sections.get(key(sx, sy, sz));
        if (s != null) {
            sections.remove(s.key);
            detach(s);
        }
    }

    /** A part of the world that used to be missing is there now: sections next to it must look again. */
    public void loaded(int sx, int sy, int sz) {
        for (int n = 0; n < 27; n++) {
            Section t = sections.get(key(sx + n % 3 - 1, sy + n / 9 - 1, sz + n / 3 % 3 - 1));
            if (t != null) {
                int back = 26 - n;
                if (t.near[back] == outside) {
                    t.near[back] = null;
                    wakeBox(t, 0, 0, 0, 15, 15, 15);
                }
            }
        }
    }

    private void detach(Section s) {
        for (int n = 0; n < 27; n++) {
            Section t = s.near[n];
            if (t != null && t != s && t != outside) {
                t.near[26 - n] = null;
            }
        }
        // A neighbour can know this section without the reverse being filled in, so ask the map as well.
        for (int n = 0; n < 27; n++) {
            Section t = sections.get(key(s.sx + n % 3 - 1, s.sy + n / 9 - 1, s.sz + n / 3 % 3 - 1));
            if (t != null) {
                t.near[26 - n] = null;
            }
        }
        if (s.listedAwake) {
            s.listedAwake = false;
            awake.remove(s);
        }
        if (s.listedChanged) {
            s.listedChanged = false;
            changedList.remove(s);
        }
        for (int i = passNext; i < passSize; i++) {
            if (pass[i] == s) {
                pass[i] = null;
            }
        }
    }

    private void dropUnused() {
        List<Section> drop = new ArrayList<>();
        for (Section s : sections.values()) {
            if (!s.listedAwake && !s.listedChanged && step - s.lastUsedStep >= KEEP_STEPS && !nextToAwake(s)) {
                drop.add(s);
            }
        }
        for (Section s : drop) {
            sections.remove(s.key);
        }
        for (Section s : drop) {
            detach(s);
        }
    }

    private static boolean nextToAwake(Section s) {
        for (Section n : s.near) {
            if (n != null && n.listedAwake) {
                return true;
            }
        }
        return false;
    }

    /** Sections with cells changed since {@link #clearChanged()}. */
    public Collection<Section> changedSections() {
        return changedList;
    }

    /** Call after writing {@link #changedSections()} to the world. */
    public void clearChanged() {
        for (Section s : changedList) {
            s.clearChanged();
            s.listedChanged = false;
        }
        changedList.clear();
    }

    /** The cell at a position (see {@link Cells}), loading its section if needed. */
    public byte get(int x, int y, int z) {
        Section s = sectionOrOutside(x >> 4, y >> 4, z >> 4);
        return s.cells[Section.index(x & 15, y & 15, z & 15)];
    }

    public boolean tracks(int sx, int sy, int sz) {
        return sections.containsKey(key(sx, sy, sz));
    }

    public boolean isAwake(int sx, int sy, int sz) {
        Section s = sections.get(key(sx, sy, sz));
        return s != null && s.listedAwake;
    }

    /** True if nothing at all is waiting to move. */
    public boolean asleep() {
        return awake.isEmpty();
    }

    /** True if a step was cut short by the budget and is still being finished. */
    public boolean midStep() {
        return passNext < passSize;
    }

    public int awakeSections() {
        return awake.size();
    }

    public int trackedSections() {
        return sections.size();
    }

    /** Steps started since the start. One per tick at full speed; fewer when the budget cuts steps short. */
    public int steps() {
        return step;
    }

    /** Cells visited by the last finished step: how many are awake (and due for an update). */
    public int lastStepCells() {
        return lastStepCells;
    }

    /** Section coordinates packed into one long: 22 bits x, 22 bits z, 20 bits y. */
    static long key(int sx, int sy, int sz) {
        return (sx & 0x3FFFFFL) << 42 | (sz & 0x3FFFFFL) << 20 | sy & 0xFFFFFL;
    }
}
