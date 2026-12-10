package dev.arcana.staves.engine;

/**
 * The numbers that make one tier of staff behave differently. All times are in game ticks (20 per second).
 *
 * @param capacity         number of spell slots
 * @param manaMax          size of the staff's own mana pool
 * @param manaChargePerSec mana regained per second
 * @param castDelayTicks   base wait between one cast and the next within a sequence
 * @param rechargeTicks    base wait after the last spell before the staff can be used again
 * @param spreadDeg        total cone angle in degrees that shots can deviate within
 */
public record StaffStats(int capacity, double manaMax, double manaChargePerSec,
                         int castDelayTicks, int rechargeTicks, double spreadDeg) {

    public double manaChargePerTick() {
        return manaChargePerSec / 20.0;
    }
}
