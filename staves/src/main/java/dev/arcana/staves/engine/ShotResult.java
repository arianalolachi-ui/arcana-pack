package dev.arcana.staves.engine;

import java.util.List;

/**
 * What one pull of the trigger did. Produced by {@link Shot#fire}.
 *
 * @param emissions the things to fire now (may be empty)
 * @param fizzles   spells skipped because there was not enough mana
 * @param manaSpent mana spent by this shot
 * @param manaLeft  mana remaining after this shot
 * @param waitTicks game ticks before the staff may fire again (cast delay, or the recharge time
 *                  when this shot ran the row out)
 * @param reloaded  true if this shot ran the row out, so the staff is back at the start of its row
 * @param next      the staff's position for the following shot; save it
 * @param castSlots row positions (deck indices) of the spells this shot played, in draw order: the shot's own
 *                  draw, the spells its modifiers, multicasts and triggers drew, wrapped ones included
 * @param usesSpent row positions of the spells that lost a use, once per use; take them off with
 *                  {@code StaffData.afterShot}
 * @param healthSpent health points the caster paid, never their last one
 * @param goldSpent   gold the caster paid
 */
public record ShotResult(List<Emission> emissions, int fizzles, double manaSpent, double manaLeft,
                         int waitTicks, boolean reloaded, WandState next, List<Integer> castSlots,
                         List<Integer> usesSpent, double healthSpent, int goldSpent) {
}
