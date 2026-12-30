package dev.arcana.world.engine;

import dev.arcana.staves.engine.SpellDef;

import java.util.ArrayList;
import java.util.List;

/**
 * What a rest room's shop sells, from the run's seed. As in Noita: a coin decides between spells (two rows) and staffs
 * (one row), and one of the columns is on sale at half price.
 */
public record Stock(boolean staffs, List<Offer> offers) {

    public static final int COLUMNS = 5;
    /** With every copy of the perk that adds one. */
    public static final int MOST_COLUMNS = 10;
    private static final double ORDERED_CHANCE = 0.5;

    /**
     * @param row   0 is the front row
     * @param spell spell id, or null for a staff
     * @param seed  of the staff
     */
    public record Offer(int column, int row, String spell, long seed, boolean ordered, int price, boolean sale) {
    }

    /** @param rest the rest room, 0 for the first */
    public static Stock of(long runSeed, int rest) {
        return of(runSeed, rest, 0);
    }

    /** @param more columns on top (a perk); what the others hold doesn't change */
    public static Stock of(long runSeed, int rest, int more) {
        Rand r = new Rand(Rand.mix(runSeed, 500 + rest));
        int depth = rest + 1;
        boolean staffs = r.chance(0.5);
        int sale = r.below(COLUMNS);
        List<Offer> offers = new ArrayList<>();
        for (int column = 0; column < Math.min(MOST_COLUMNS, COLUMNS + more); column++) {
            for (int row = 0; row < (staffs ? 1 : 2); row++) {
                // Only the front one of the column on sale.
                boolean half = column == sale && row == 0;
                SpellDef spell = staffs ? null : Prices.pick(r, depth, d -> true);
                int price = staffs ? Prices.staff(r, depth) : Prices.spell(spell, depth);
                offers.add(new Offer(column, row, staffs ? null : spell.id(), r.nextLong(), r.chance(ORDERED_CHANCE),
                        half ? Prices.tens(price / 2.0) : price, half));
            }
        }
        return new Stock(staffs, List.copyOf(offers));
    }
}
