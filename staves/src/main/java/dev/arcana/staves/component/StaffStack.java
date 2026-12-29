package dev.arcana.staves.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.staves.engine.FoundStaff;
import dev.arcana.staves.engine.Loadout;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffGenerator;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.WandState;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.core.component.DataComponents;
import dev.arcana.staves.registry.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What one staff is, read from and written to its item stack. Use this rather than the tier's stats: a staff can have
 * stats of its own (found in the world, or changed by a perk).
 */
public final class StaffStack {

    public static final Codec<StaffStats> STATS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("capacity").forGetter(StaffStats::capacity),
            Codec.DOUBLE.fieldOf("mana_max").forGetter(StaffStats::manaMax),
            Codec.DOUBLE.fieldOf("mana_charge").forGetter(StaffStats::manaChargePerSec),
            Codec.INT.fieldOf("cast_delay").forGetter(StaffStats::castDelayTicks),
            Codec.INT.fieldOf("recharge").forGetter(StaffStats::rechargeTicks),
            Codec.DOUBLE.optionalFieldOf("spread", 0.0).forGetter(StaffStats::spreadDeg),
            Codec.INT.optionalFieldOf("spells_per_cast", 1).forGetter(StaffStats::spellsPerCast),
            Codec.BOOL.optionalFieldOf("shuffle", false).forGetter(StaffStats::shuffle),
            Codec.DOUBLE.optionalFieldOf("speed", 1.0).forGetter(StaffStats::speedMult)
    ).apply(i, StaffStats::new));

    public static final StreamCodec<ByteBuf, StaffStats> STATS_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StaffStats::capacity,
            ByteBufCodecs.DOUBLE, StaffStats::manaMax,
            ByteBufCodecs.DOUBLE, StaffStats::manaChargePerSec,
            ByteBufCodecs.VAR_INT, StaffStats::castDelayTicks,
            ByteBufCodecs.VAR_INT, StaffStats::rechargeTicks,
            ByteBufCodecs.DOUBLE, StaffStats::spreadDeg,
            ByteBufCodecs.VAR_INT, StaffStats::spellsPerCast,
            ByteBufCodecs.BOOL, StaffStats::shuffle,
            ByteBufCodecs.DOUBLE, StaffStats::speedMult,
            StaffStats::new);

    /** For an item that isn't a staff. */
    private static final StaffStats NO_STAFF = new StaffStats(1, 1, 0, 0, 0, 0.0);

    /** The most always-cast spells a staff can get (Noita's perk stops at four as well). */
    public static final int MAX_ALWAYS_CAST = 4;

    private StaffStack() {
    }

    /** The staff's spells, mana and place in its row. */
    public static StaffData data(ItemStack staff) {
        return staff.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
    }

    public static void setData(ItemStack staff, StaffData data) {
        staff.set(ModComponents.STAFF_DATA, data);
    }

    /** The staff's own stats, or its tier's if it has none. */
    public static StaffStats stats(ItemStack staff) {
        StaffStats own = staff.get(ModComponents.STAFF_STATS);
        if (own != null) {
            return own;
        }
        return staff.getItem() instanceof StaffItem item ? item.tier().stats() : NO_STAFF;
    }

    /**
     * Gives the staff stats of its own; null goes back to its tier's. Its spells stay, except those in slots it no
     * longer has.
     *
     * @return the ids of the spells that fell out
     */
    public static List<String> setStats(ItemStack staff, StaffStats stats) {
        if (stats == null) {
            staff.remove(ModComponents.STAFF_STATS);
        } else {
            staff.set(ModComponents.STAFF_STATS, stats);
        }
        shuffleOnce(staff);
        StaffData data = data(staff);
        int capacity = stats(staff).capacity();
        if (data.spells().size() <= capacity) {
            return List.of();
        }
        List<String> out = new ArrayList<>(data.spells().subList(capacity, data.spells().size()));
        out.removeIf(String::isEmpty);
        setData(staff, data.cutTo(capacity));
        return out;
    }

    /**
     * A staff as it lies in the world at this depth (1 is the first layer): the same one for the same seed.
     *
     * @param inOrder never a shuffle staff
     */
    public static ItemStack found(long seed, int level, boolean inOrder) {
        FoundStaff found = StaffGenerator.roll(seed, level, inOrder);
        ItemStack staff = new ItemStack(ModItems.staff(found.look()));
        setData(staff, StaffData.EMPTY.withSpells(found.row()));
        setStats(staff, found.stats());
        setAlwaysCast(staff, found.alwaysCast());
        if (found.rare()) {
            staff.set(DataComponents.RARITY, Rarity.EPIC); // the purple name shows it is special
        }
        return staff;
    }

    /** The staff as the spell engine sees it. */
    public static Loadout loadout(ItemStack staff) {
        StaffData data = data(staff);
        return new Loadout(stats(staff), Spells.deck(data.spells()), Spells.deck(alwaysCast(staff)),
                data.filledSlots().stream().map(data::usesLeft).toList());
    }

    /** Ids of the spells the staff casts with every shot, outside its row. */
    public static List<String> alwaysCast(ItemStack staff) {
        return staff.getOrDefault(ModComponents.ALWAYS_CAST, List.of());
    }

    public static void setAlwaysCast(ItemStack staff, List<String> spells) {
        if (spells.isEmpty()) {
            staff.remove(ModComponents.ALWAYS_CAST);
        } else {
            staff.set(ModComponents.ALWAYS_CAST, List.copyOf(spells));
        }
    }

    /** One more always-cast spell. False if the staff has {@link #MAX_ALWAYS_CAST} already or the id is unknown. */
    public static boolean addAlwaysCast(ItemStack staff, String spell) {
        List<String> spells = new ArrayList<>(alwaysCast(staff));
        if (spells.size() >= MAX_ALWAYS_CAST || Spells.get(spell) == null) {
            return false;
        }
        spells.add(spell);
        setAlwaysCast(staff, spells);
        return true;
    }

    /**
     * Slot number (0-based) of the spell the next shot draws first, or -1: it has none, or it shuffles, and then what
     * comes next is a surprise.
     */
    public static int nextSlot(ItemStack staff) {
        Loadout loadout = loadout(staff);
        int next = loadout.stats().shuffle() ? -1 : loadout.next(data(staff).wandState());
        return next < 0 ? -1 : data(staff).filledSlots().get(next);
    }

    /** Gives every spell with limited uses all of them back (what Noita's spell refresher does). */
    public static void refreshSpells(ItemStack staff) {
        setData(staff, data(staff).withAllUses());
    }

    /** Shuffles a shuffle staff that has no order yet. Server only: the client is told the result. */
    public static void shuffleOnce(ItemStack staff) {
        if (stats(staff).shuffle() && data(staff).seed() == 0L) {
            setData(staff, data(staff).withSeed(WandState.nextSeed(ThreadLocalRandom.current().nextLong())));
        }
    }

    /** Mana right now. */
    public static double mana(ItemStack staff, long gameTime) {
        return data(staff).manaNow(stats(staff), gameTime);
    }
}
