package dev.arcana.materials.world;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.compat.StavesHooks;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Contact;
import dev.arcana.materials.sim.Current;
import dev.arcana.materials.sim.Material;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Electricity in the world. A discharge ({@link Current}) that meets metal or a liquid that conducts runs on through it, and
 * for a moment whoever touches a cell it went through is hurt and can't move, whose it is included. Other mods start one
 * with {@link #along}, {@link #near} or {@link #at}; each is cheap to call when nothing there conducts.
 *
 * <p>Bounded: so many discharges at a time, so many cells a tick between them, and none starts where one is running already.
 */
public final class Shocks {
    /** Energy of a stroke of lightning, in cells it runs through. */
    public static final int STRONG = 240;
    /** Of something that only carries a charge. */
    public static final int WEAK = 60;

    /** The farthest {@link #near} looks, in blocks. */
    private static final int REACH = 4;
    private static final int MOST_RUNNING = 24;
    /** Cells a tick: for one discharge, and for all of them in a dimension. */
    private static final int EACH = 40;
    private static final int ALL = 480;
    private static final int MOST_SPENT = 800;
    /** Ticks a cell stays dangerous. Longer than between two looks at a creature ({@link Bodies}), so nobody is missed. */
    private static final int LIVE = 6;
    /** Blocks between two places {@link #along} looks at, and the most of them. */
    private static final double STEP = 0.4;
    private static final int MOST_STEPS = 80;
    /** How far into a wall it looks for metal. */
    private static final double INTO = 0.1;
    /** One cell in this many shows a spark, and the most a tick. */
    private static final int SPARKS = 12;
    private static final int MOST_SPARKS = 12;
    private static final double TOUCH = 0.06;
    /** Creatures bigger than this many blocks on a side are only looked at up to there. */
    private static final int MOST_BLOCKS = 6;

    private static final boolean STAVES = FabricLoader.getInstance().isModLoaded("arcana_staves");
    private static final Identifier STUNNED = ArcanaMaterials.id("shocked");

    private record Running(Current current, Entity by) {
    }

    private record Reached(long pos, Running by, long until) {
    }

    /** Game times: when a creature can move again, be stunned again and be hurt again. */
    private static final class Victim {
        private long moves;
        private long stuns;
        private long hurts;
        private boolean held;
    }

    private static final Map<LivingEntity, Victim> VICTIMS = new WeakHashMap<>();

    private final ServerLevel level;
    private final List<Running> running = new ArrayList<>();
    private final Long2ObjectOpenHashMap<Running> live = new Long2ObjectOpenHashMap<>();
    /** The cells in {@link #live}, the oldest first. */
    private final ArrayDeque<Reached> order = new ArrayDeque<>();
    private int sparks;
    private int reached;
    /** Cells this tick, those of discharges that began in it included. */
    private int spent;
    // Measured: nanoseconds of this tick, of all since the last reset, and so on.
    private long taken;
    private long nanos;
    private long worst;
    private long ran;
    private int ticks;
    private int mostCells;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

    Shocks(ServerLevel level) {
        this.level = level;
    }

    // ------------------------------------------------------------------ for whoever makes lightning

    /**
     * Something charged went from one place to another: the first cell on its way that conducts takes it on.
     *
     * @param by whose it is, or null. It isn't spared
     * @return whether there was one
     */
    public static boolean along(ServerLevel level, Vec3 from, Vec3 to, int energy, Entity by) {
        Vec3 way = to.subtract(from);
        double length = way.length() + INTO;
        Vec3 dir = way.lengthSqr() < 1.0E-8 ? Vec3.ZERO : way.normalize();
        int steps = Math.min(MOST_STEPS, Mth.ceil(length / STEP));
        BlockPos last = null;
        for (int i = 0; i <= steps; i++) {
            BlockPos pos = BlockPos.containing(from.add(dir.scale(length * i / steps)));
            if (!pos.equals(last) && at(level, pos, energy, by)) {
                return true;
            }
            last = pos;
        }
        return false;
    }

    /** Something charged is here: the nearest cell within {@code radius} (at most 4) that conducts takes it on. */
    public static boolean near(ServerLevel level, Vec3 at, double radius, int energy, Entity by) {
        double most = Math.min(radius, REACH);
        BlockPos best = null;
        double least = most * most;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.x - most, at.y - most, at.z - most),
                BlockPos.containing(at.x + most, at.y + most, at.z + most))) {
            double far = new AABB(pos).distanceToSqr(at);
            if (far <= least && (best == null || far < least) && conducts(level, pos)) {
                best = pos.immutable();
                least = far;
            }
        }
        return best != null && at(level, best, energy, by);
    }

    /** Starts one in this cell. Returns false if it doesn't conduct; true also if it is charged already. */
    public static boolean at(ServerLevel level, BlockPos pos, int energy, Entity by) {
        LevelSim sim = Simulations.of(level);
        if (sim == null || !conducts(level, pos)) {
            return false;
        }
        sim.shocks().start(pos, energy, by);
        return true;
    }

    /** True for metal and for liquids that carry electricity. */
    public static boolean conducts(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && ModBlocks.conducts(level.getBlockState(pos));
    }

    /** Whether a shock keeps this creature from moving right now. */
    public static boolean isStunned(LivingEntity creature) {
        Victim v = VICTIMS.get(creature);
        return v != null && v.held;
    }

    // ------------------------------------------------------------------ running

    private void start(BlockPos pos, int energy, Entity by) {
        if (running.size() >= MOST_RUNNING || live.containsKey(pos.asLong())) {
            return;
        }
        Running r = new Running(new Current(pos.getX(), pos.getY(), pos.getZ(), energy, level.getRandom().nextLong()), by);
        // Off at once: the blast a stroke of lightning ends in throws away the water it struck.
        long from = System.nanoTime();
        advance(r, EACH);
        taken += System.nanoTime() - from;
        if (!r.current.isOver()) {
            running.add(r);
        }
        level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.25F, 1.9F);
    }

    /** How many cells are dangerous now. */
    public int liveCells() {
        return live.size();
    }

    /** Whether touching this cell is dangerous now. */
    public boolean isLive(BlockPos pos) {
        return live.containsKey(pos.asLong());
    }

    public int running() {
        return running.size();
    }

    /** What it cost since the last reset: milliseconds a tick, and cells. */
    public String timing() {
        return String.format(Locale.ROOT, "%.3f ms, worst %.3f; %d cells, worst %d", nanos / 1e6 / Math.max(1, ticks),
                worst / 1e6, ran / Math.max(1, ticks), mostCells);
    }

    public void resetTiming() {
        nanos = worst = ran = 0;
        ticks = mostCells = 0;
    }

    void tick() {
        // Together with what began since the last one.
        nanos += taken;
        worst = Math.max(worst, taken);
        ran += spent;
        mostCells = Math.max(mostCells, spent);
        ticks++;
        taken = 0;
        long from = System.nanoTime();
        run();
        taken += System.nanoTime() - from;
    }

    private void run() {
        long now = level.getGameTime();
        release(now);
        while (!order.isEmpty() && order.peek().until <= now) {
            Reached r = order.poll();
            live.remove(r.pos, r.by); // unless another went through since
        }
        spent = 0;
        sparks = 0;
        if (running.isEmpty()) {
            return;
        }
        int each = Math.max(1, Math.min(EACH, ALL / running.size()));
        for (Iterator<Running> all = running.iterator(); all.hasNext(); ) {
            Running r = all.next();
            advance(r, each);
            if (r.current.isOver()) {
                all.remove();
            }
        }
    }

    private void advance(Running r, int cells) {
        long until = level.getGameTime() + LIVE;
        spent += r.current.run(Math.min(cells, MOST_SPENT - spent), (x, y, z) -> conducts(level, at.set(x, y, z)),
                (x, y, z, fx, fy, fz) -> {
                    long pos = BlockPos.asLong(x, y, z);
                    live.put(pos, r);
                    order.add(new Reached(pos, r, until));
                    if (reached++ % SPARKS == 0 && sparks < MOST_SPARKS) {
                        sparks++;
                        spark(new Vec3(fx, fy, fz), new Vec3(x, y, z));
                    }
                });
    }

    private void spark(Vec3 from, Vec3 to) {
        Vec3 a = from.add(level.getRandom().nextDouble(), level.getRandom().nextDouble(), level.getRandom().nextDouble());
        Vec3 b = to.add(level.getRandom().nextDouble(), level.getRandom().nextDouble(), level.getRandom().nextDouble());
        if (STAVES) {
            StavesHooks.arc(level, a, b);
        } else {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y, b.z, 3, 0.2, 0.2, 0.2, 0.1);
        }
    }

    // ------------------------------------------------------------------ creatures

    /** At every look at a creature: shocks it if it touches a cell that is live. */
    void look(LivingEntity creature) {
        if (live.isEmpty()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        AABB skin = creature.getBoundingBox().inflate(TOUCH);
        int x1 = Math.min(Mth.floor(skin.maxX), Mth.floor(skin.minX) + MOST_BLOCKS);
        int y1 = Math.min(Mth.floor(skin.maxY), Mth.floor(skin.minY) + MOST_BLOCKS);
        int z1 = Math.min(Mth.floor(skin.maxZ), Mth.floor(skin.minZ) + MOST_BLOCKS);
        for (int y = Mth.floor(skin.minY); y <= y1; y++) {
            for (int z = Mth.floor(skin.minZ); z <= z1; z++) {
                for (int x = Mth.floor(skin.minX); x <= x1; x++) {
                    Running r = live.get(BlockPos.asLong(x, y, z));
                    if (r != null && touches(creature.getBoundingBox(), pos.set(x, y, z))) {
                        shock(level, creature, r.by);
                        return;
                    }
                }
            }
        }
    }

    /** Metal shocks whoever stands on it or leans on it; a liquid only who is in it, and it may be shallow. */
    private boolean touches(AABB body, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (ModBlocks.of(state).kind() == Material.Kind.LIQUID) {
            return body.intersects(new AABB(pos).setMaxY(pos.getY() + Cells.amount(ModBlocks.cell(state)) / (double) Cells.FULL));
        }
        return state.getFluidState().isEmpty() || body.intersects(new AABB(pos));
    }

    /**
     * One shock: hurts, and keeps the creature from moving for a moment, unless something protects it from the damage.
     *
     * @param by whose it is, or null
     */
    public static void shock(ServerLevel level, LivingEntity creature, Entity by) {
        long now = level.getGameTime();
        Victim v = VICTIMS.computeIfAbsent(creature, c -> new Victim());
        if (now < v.hurts) {
            return;
        }
        DamageSource source = ModDamage.source(level, ModDamage.SHOCK, by);
        // Asked first: the hit itself also comes to nothing right after another one, and that is no protection.
        if (creature.isInvulnerableTo(level, source)
                || !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(creature, source, (float) Contact.SHOCK)) {
            return;
        }
        v.hurts = now + Contact.SHOCK_RESTS;
        ModDamage.hurt(level, creature, source, Contact.SHOCK);
        if (now >= v.stuns && creature.isAlive()) {
            v.moves = now + Contact.STUN;
            v.stuns = v.moves + Contact.STUN_RESTS;
            hold(creature, v, true);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, creature.getX(), creature.getY(0.5), creature.getZ(), 8,
                creature.getBbWidth() * 0.4, creature.getBbHeight() * 0.3, creature.getBbWidth() * 0.4, 0.2);
    }

    private void release(long now) {
        for (Iterator<Map.Entry<LivingEntity, Victim>> all = VICTIMS.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<LivingEntity, Victim> e = all.next();
            if (e.getKey().level() != level) {
                continue;
            }
            Victim v = e.getValue();
            if (v.held && now >= v.moves) {
                hold(e.getKey(), v, false);
            }
            if (now >= v.stuns && now >= v.hurts) {
                all.remove();
            }
        }
    }

    private static void hold(LivingEntity creature, Victim v, boolean on) {
        v.held = on;
        double share = on ? -1.0 : 0.0;
        StainEffects.set(creature, Attributes.MOVEMENT_SPEED, STUNNED, share);
        StainEffects.set(creature, Attributes.FLYING_SPEED, STUNNED, share);
        StainEffects.set(creature, Attributes.JUMP_STRENGTH, STUNNED, share);
        if (STAVES) {
            StavesHooks.lift(creature, STUNNED, share);
        }
    }
}
