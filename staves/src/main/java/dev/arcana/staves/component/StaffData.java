package dev.arcana.staves.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.staves.engine.ShotResult;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.WandState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything one staff remembers, stored on the item stack as a data component.
 *
 * @param spells      spell ids by slot; "" is an empty slot. May be shorter than the staff's capacity.
 * @param mana        mana at {@code manaTick}, or {@link #FULL} (-1) meaning "never used, treat as full"
 * @param manaTick    game time at which {@code mana} was recorded; regeneration is computed lazily from it
 * @param pos         how far the staff is in this pass over its row (see engine.WandState); 0 = the start
 * @param rechargeAcc recharge changes collected from spells drawn so far in this pass (see engine.Shot)
 * @param readyTick   game time from which the staff may fire again (cast delay or recharge)
 * @param swings      shots that fired something, ever; picks which of the swing animations plays (client)
 * @param swingTick   game time of the last such shot; the client times the swing animation from it
 * @param castSlots   row positions (among filled slots) the last shot that fired played; the HUD highlights them
 * @param seed        decides the order of this pass on a shuffle staff (see engine.WandState); 0 = none yet
 * @param uses        uses left by slot, for spells with limited uses; {@link #ALL_USES}, or a list that ends sooner,
 *                    is a spell that still has them all. Read it with {@link #usesLeft}
 * @param alternate   see engine.WandState
 * @param skipped     see engine.WandState
 */
public record StaffData(List<String> spells, double mana, long manaTick,
                        int pos, int rechargeAcc, long readyTick, int swings, long swingTick,
                        List<Integer> castSlots, long seed, List<Integer> uses, boolean alternate, List<Integer> skipped) {
    private static final int ALL_USES = -1;
    public static final double FULL = -1.0;
    public static final StaffData EMPTY = new StaffData(List.of(), FULL, 0L, 0, 0, 0L, 0, Long.MIN_VALUE / 2,
            List.of(), 0L, List.of(), false, List.of());

    public static final Codec<StaffData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("spells", List.of()).forGetter(StaffData::spells),
            Codec.DOUBLE.optionalFieldOf("mana", FULL).forGetter(StaffData::mana),
            Codec.LONG.optionalFieldOf("mana_tick", 0L).forGetter(StaffData::manaTick),
            Codec.INT.optionalFieldOf("pos", 0).forGetter(StaffData::pos),
            Codec.INT.optionalFieldOf("recharge_acc", 0).forGetter(StaffData::rechargeAcc),
            Codec.LONG.optionalFieldOf("ready_tick", 0L).forGetter(StaffData::readyTick),
            Codec.INT.optionalFieldOf("swings", 0).forGetter(StaffData::swings),
            Codec.LONG.optionalFieldOf("swing_tick", Long.MIN_VALUE / 2).forGetter(StaffData::swingTick),
            Codec.INT.listOf().optionalFieldOf("cast_slots", List.of()).forGetter(StaffData::castSlots),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(StaffData::seed),
            Codec.INT.listOf().optionalFieldOf("uses", List.of()).forGetter(StaffData::uses),
            Codec.BOOL.optionalFieldOf("alternate", false).forGetter(StaffData::alternate),
            Codec.INT.listOf().optionalFieldOf("skipped", List.of()).forGetter(StaffData::skipped)
    ).apply(i, StaffData::new));

    public static final StreamCodec<ByteBuf, StaffData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), StaffData::spells,
            ByteBufCodecs.DOUBLE, StaffData::mana,
            ByteBufCodecs.VAR_LONG, StaffData::manaTick,
            ByteBufCodecs.VAR_INT, StaffData::pos,
            ByteBufCodecs.VAR_INT, StaffData::rechargeAcc,
            ByteBufCodecs.VAR_LONG, StaffData::readyTick,
            ByteBufCodecs.VAR_INT, StaffData::swings,
            ByteBufCodecs.LONG, StaffData::swingTick,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StaffData::castSlots,
            ByteBufCodecs.LONG, StaffData::seed,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StaffData::uses,
            ByteBufCodecs.BOOL, StaffData::alternate,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StaffData::skipped,
            StaffData::new);

    public StaffData {
        spells = List.copyOf(spells);
        castSlots = List.copyOf(castSlots);
        uses = List.copyOf(uses);
        skipped = List.copyOf(skipped);
    }

    /** Uses left of the spell in this slot (0-based), or SpellDef.UNLIMITED if it doesn't run out or is empty. */
    public int usesLeft(int slot) {
        SpellDef def = slot >= 0 && slot < spells.size() ? Spells.get(spells.get(slot)) : null;
        if (def == null || !def.limited()) {
            return SpellDef.UNLIMITED;
        }
        return slot < uses.size() && uses.get(slot) != ALL_USES ? uses.get(slot) : def.maxUses();
    }

    /** Mana right now, after regenerating since it was last recorded. */
    public double manaNow(StaffStats stats, long gameTime) {
        if (mana < 0) {
            return stats.manaMax();
        }
        double elapsed = Math.max(0L, gameTime - manaTick);
        return Math.min(stats.manaMax(), mana + stats.manaChargePerTick() * elapsed);
    }

    /**
     * Whether its wait is a recharge rather than a cast delay. A refresh goes back to the first spell as well, but the
     * recharge its row has gathered so far still stands.
     */
    public boolean recharging() {
        return pos == 0 && rechargeAcc == 0;
    }

    /** Where the staff is in its row, in the engine's terms. */
    public WandState wandState() {
        return new WandState(pos, rechargeAcc, seed, alternate, skipped);
    }

    /** True once the cast delay or recharge from the last shot is over. */
    public boolean isReady(long gameTime) {
        return gameTime >= readyTick;
    }

    /**
     * The staff after a shot: new mana, new position, and the next allowed fire time. The wait is at
     * least one tick so a staff never fires twice in the same tick.
     */
    public StaffData afterShot(ShotResult result, long gameTime) {
        WandState next = result.next();
        boolean fired = !result.emissions().isEmpty();
        return new StaffData(spells, result.manaLeft(), gameTime, next.pos(), next.rechargeAcc(),
                gameTime + Math.max(1, result.waitTicks()),
                fired ? swings + 1 : swings, fired ? gameTime : swingTick, fired ? result.castSlots() : castSlots,
                next.seed(), afterSpending(result.usesSpent()), next.alternate(), next.skipped());
    }

    /** The saved uses after the spells at these row positions lost one each. */
    private List<Integer> afterSpending(List<Integer> spent) {
        if (spent.isEmpty()) {
            return uses;
        }
        List<Integer> out = new ArrayList<>();
        for (int slot = 0; slot < spells.size(); slot++) {
            out.add(usesLeft(slot));
        }
        List<Integer> slots = filledSlots();
        for (int i : spent) {
            out.set(slots.get(i), out.get(slots.get(i)) - 1);
        }
        return out;
    }

    /** Every spell with limited uses has them all again. */
    public StaffData withAllUses() {
        return new StaffData(spells, mana, manaTick, pos, rechargeAcc, readyTick, swings, swingTick, castSlots, seed,
                List.of(), alternate, skipped);
    }

    /** Changes the mana only (used by /staff refill). */
    public StaffData withMana(double newMana, long gameTime) {
        return new StaffData(spells, newMana, gameTime, pos, rechargeAcc, readyTick, swings, swingTick, castSlots,
                seed, uses, alternate, skipped);
    }

    /** With this seed for its shuffling, if it is a shuffle staff. */
    public StaffData withSeed(long newSeed) {
        return new StaffData(spells, mana, manaTick, pos, rechargeAcc, readyTick, swings, swingTick, castSlots,
                newSeed, uses, alternate, skipped);
    }

    /**
     * New spell row of fresh spells, with all their uses. The staff goes back to the start of the row, forgets
     * collected recharge and shuffles anew.
     */
    public StaffData withSpells(List<String> newSpells) {
        return withSpells(newSpells, List.of());
    }

    /** New spell row with the uses each spell has left, by slot ({@link #usesLeft}). */
    public StaffData withSpells(List<String> newSpells, List<Integer> newUses) {
        return new StaffData(newSpells, mana, manaTick, 0, 0, readyTick, swings, swingTick, List.of(), reshuffled(),
                newUses, false, List.of());
    }

    /** Only the first {@code capacity} slots, and what is in them. */
    public StaffData cutTo(int capacity) {
        return spells.size() <= capacity ? this : withSpells(spells.subList(0, capacity),
                uses.subList(0, Math.min(capacity, uses.size())));
    }

    /** Puts a fresh spell in one slot (0-based). The caller checks the index against the staff's capacity. */
    public StaffData withSlot(int index, String spellId, int capacity) {
        List<String> list = new ArrayList<>(spells);
        while (list.size() < capacity) {
            list.add("");
        }
        list.set(index, spellId);
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            left.add(i == index || i >= uses.size() ? ALL_USES : uses.get(i));
        }
        return withSpells(list, left);
    }

    /** Back to the start of the row, ready to fire now (used by /staff reset). */
    public StaffData reset() {
        return new StaffData(spells, mana, manaTick, 0, 0, 0L, swings, swingTick, List.of(), reshuffled(), uses,
                false, List.of());
    }

    private long reshuffled() {
        return seed == 0L ? 0L : WandState.nextSeed(seed);
    }

    /** Slot number (0-based) of each filled slot: turns the engine's row indices into slots. */
    public List<Integer> filledSlots() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < spells.size(); i++) {
            if (Spells.get(spells.get(i)) != null) {
                out.add(i);
            }
        }
        return out;
    }
}
