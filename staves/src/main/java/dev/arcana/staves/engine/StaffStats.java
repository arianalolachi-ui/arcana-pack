package dev.arcana.staves.engine;

/**
 * The numbers of one staff, the same set a Noita wand has. Every staff can have its own; one that doesn't uses those of
 * its tier ({@link StaffTier}). All times are in game ticks (20 per second).
 *
 * @param capacity         number of spell slots, 1 to {@link #MAX_CAPACITY}. Always-cast spells don't take one
 * @param manaMax          size of the staff's own mana pool
 * @param manaChargePerSec mana regained per second
 * @param castDelayTicks   base wait between one cast and the next within a pass. May be below zero: that makes up for
 *                         slow spells ({@link Shot} never waits less than nothing)
 * @param rechargeTicks    base wait after the last spell before the staff can be used again. May be below zero too
 * @param spreadDeg        total cone angle in degrees that shots can deviate within. Below zero it cancels the spread
 *                         that spells add
 * @param spellsPerCast    how many spells one pull of the trigger draws
 * @param shuffle          casts its spells in a new random order every pass
 * @param speedMult        multiplies the speed of what the staff fires, but not of trigger payloads. Noita rolls this
 *                         for each wand and never shows it
 */
public record StaffStats(int capacity, double manaMax, double manaChargePerSec, int castDelayTicks, int rechargeTicks,
                         double spreadDeg, int spellsPerCast, boolean shuffle, double speedMult) {

    /** The most slots a staff can have. */
    public static final int MAX_CAPACITY = 26;

    public StaffStats {
        capacity = Math.clamp(capacity, 1, MAX_CAPACITY);
        manaMax = Math.max(1.0, manaMax);
        manaChargePerSec = Math.max(0.0, manaChargePerSec);
        spellsPerCast = Math.clamp(spellsPerCast, 1, MAX_CAPACITY);
        speedMult = speedMult > 0.0 ? speedMult : 1.0;
    }

    /** One spell per cast, in order, at normal speed. */
    public StaffStats(int capacity, double manaMax, double manaChargePerSec, int castDelayTicks, int rechargeTicks,
                      double spreadDeg) {
        this(capacity, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, spreadDeg, 1, false, 1.0);
    }

    public double manaChargePerTick() {
        return manaChargePerSec / 20.0;
    }

    public StaffStats withCapacity(int n) {
        return new StaffStats(n, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, spreadDeg, spellsPerCast,
                shuffle, speedMult);
    }

    public StaffStats withMana(double max, double chargePerSec) {
        return new StaffStats(capacity, max, chargePerSec, castDelayTicks, rechargeTicks, spreadDeg, spellsPerCast,
                shuffle, speedMult);
    }

    public StaffStats withDelays(int castDelay, int recharge) {
        return new StaffStats(capacity, manaMax, manaChargePerSec, castDelay, recharge, spreadDeg, spellsPerCast,
                shuffle, speedMult);
    }

    public StaffStats withSpread(double degrees) {
        return new StaffStats(capacity, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, degrees,
                spellsPerCast, shuffle, speedMult);
    }

    public StaffStats withSpellsPerCast(int n) {
        return new StaffStats(capacity, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, spreadDeg, n,
                shuffle, speedMult);
    }

    public StaffStats withShuffle(boolean on) {
        return new StaffStats(capacity, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, spreadDeg,
                spellsPerCast, on, speedMult);
    }

    public StaffStats withSpeed(double mult) {
        return new StaffStats(capacity, manaMax, manaChargePerSec, castDelayTicks, rechargeTicks, spreadDeg,
                spellsPerCast, shuffle, mult);
    }
}
