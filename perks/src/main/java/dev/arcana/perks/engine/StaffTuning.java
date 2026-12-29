package dev.arcana.perks.engine;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.TriggerKind;

import java.util.List;
import java.util.random.RandomGenerator;

/** What the one-off staff perks do to the numbers of a staff. They change it for good; there is nothing to give back. */
public final class StaffTuning {

    private static final int WELL_MANA_MIN = 100;
    private static final int WELL_MANA_MAX = 500;
    private static final double WELL_CHARGE_MULT_MIN = 2.0;
    private static final double WELL_CHARGE_MULT_MAX = 3.5;
    private static final double WELL_CHARGE_ADD_MIN = 80.0;
    private static final double WELL_CHARGE_ADD_MAX = 250.0;

    private static final double BRISK_SHARE = 0.8;
    private static final int BRISK_CAST = 1;
    private static final int BRISK_RECHARGE = 2;
    private static final double BRISK_CHARGE = 25.0;

    private static final int ROOMY_MAX = 3;

    /** Half the time Constant Spell picks one of these, which suit any staff. */
    static final List<SpellDef> FAVOURITES = List.of(Spells.DAMAGE_PLUS, Spells.CRITICAL_PLUS, Spells.HOMING,
            Spells.SPEED_UP, Spells.FIRE_TRAIL);
    private static final double FAVOURITE_CHANCE = 0.5;
    /** Otherwise it is any modifier, or this often any projectile. */
    private static final double PROJECTILE_CHANCE = 0.12;

    private StaffTuning() {
    }

    /** Far more mana, half the slots. A slow staff gains a multiple of its charge speed, a fast one a fixed amount. */
    public static StaffStats deepWell(StaffStats s, RandomGenerator random) {
        double charge = s.manaChargePerSec();
        double faster = Math.min(charge * random.nextDouble(WELL_CHARGE_MULT_MIN, WELL_CHARGE_MULT_MAX),
                charge + random.nextDouble(WELL_CHARGE_ADD_MIN, WELL_CHARGE_ADD_MAX));
        return s.withMana(s.manaMax() + random.nextInt(WELL_MANA_MIN, WELL_MANA_MAX + 1), Math.round(faster))
                .withCapacity(Math.max(1, s.capacity() / 2));
    }

    /** A fifth less waiting and a little more; the waits may end up below zero, which makes up for slow spells. */
    public static StaffStats brisk(StaffStats s) {
        return s.withDelays((int) Math.round(s.castDelayTicks() * BRISK_SHARE) - BRISK_CAST,
                        (int) Math.round(s.rechargeTicks() * BRISK_SHARE) - BRISK_RECHARGE)
                .withMana(s.manaMax(), s.manaChargePerSec() + BRISK_CHARGE);
    }

    /** One to three more slots, up to the most a staff can have. */
    public static StaffStats roomy(StaffStats s, RandomGenerator random) {
        return s.withCapacity(s.capacity() + random.nextInt(1, ROOMY_MAX + 1));
    }

    /** The spell a Constant Spell puts on a staff. */
    public static SpellDef constantSpell(RandomGenerator random) {
        if (random.nextDouble() < FAVOURITE_CHANCE) {
            return pick(FAVOURITES, random);
        }
        SpellKind kind = random.nextDouble() < PROJECTILE_CHANCE ? SpellKind.PROJECTILE : SpellKind.MODIFIER;
        // Not those that give the next projectile a trigger: they are no plain modifiers, in Noita either.
        return pick(Spells.all().stream().filter(s -> s.kind() == kind && s.addedTrigger() == TriggerKind.NONE).toList(),
                random);
    }

    private static SpellDef pick(List<SpellDef> from, RandomGenerator random) {
        return from.get(random.nextInt(from.size()));
    }
}
