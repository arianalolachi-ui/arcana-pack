package dev.arcana.perks.engine;

import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Path;
import dev.arcana.staves.engine.ShotRules;

import java.util.List;

/**
 * What a player's perks do to their staff shots, as {@link ShotRules} for the staves engine.
 *
 * <p>Noita has two kinds, kept apart here: effects on the player that simply hold for every shot (critical chance,
 * homing), and changes made each time a projectile is played, which add up over a multicast.
 */
public final class PerkShots {

    static final double CRIT = 0.10;
    /** A gentle pull from afar. Alone it is too weak for fast bolts, so close by a sharp turn does the rest. */
    static final double HOMING = 0.2;
    static final double RETURN_SPEED = 2.0;
    static final double RETURN_DAMAGE = 4.0;
    static final int RETURN_LIFETIME = 8;
    static final double RETURN_PULL = 0.15;
    static final double KNOCKBACK = 0.6;
    static final double FOCUS_SPREAD = -2.5;
    static final double FOCUS_DAMAGE = 3.5;
    static final int FOCUS_DELAY = 1;
    /** Steady Focus kicks back a little; Braced Stance takes half of any push and a bit more. */
    static final double FOCUS_RECOIL = 0.12;
    static final double BRACED_RECOIL = 0.5;
    static final double BRACED_LESS = 0.1;
    static final double BRACED_SPEED = 0.8;
    static final int BOUNCES = 3;
    static final int BOUNCE_LIFETIME = 20;
    static final double SWIFT_SPEED = 1.75;
    static final double SIGHT_SPREAD = -2.0;
    static final double SIGHT_SPEED = 1.4;

    static final double FURY_DAMAGE = 5.0;
    static final double DESPERATE_DAMAGE = 3.0;
    static final int RAY_DELAY = 3;
    static final double BOLD_CRIT = 0.40;
    static final double FED_DAMAGE = 5.0;

    private PerkShots() {
    }

    /**
     * What else counts at the moment of casting.
     *
     * @param nearlyDead {@link PerkBody#nearlyDead}
     * @param foeClose   an enemy is within {@link FoeRules#BOLD_RADIUS}
     * @param fed        a Famished Spirit ate a shot just now
     * @param bonusCrit  critical chance from elsewhere, 0 to 1: blood on the caster
     * @param fullness   of the caster's stomach, 0 to 1
     */
    public record Moment(boolean nearlyDead, boolean foeClose, boolean fed, double bonusCrit, double fullness) {
        public static final Moment CALM = new Moment(false, false, false, 0.0);

        /** On an empty stomach. */
        public Moment(boolean nearlyDead, boolean foeClose, boolean fed, double bonusCrit) {
            this(nearlyDead, foeClose, fed, bonusCrit, 0.0);
        }
    }

    /**
     * @param taken the player's perk ids, one entry per copy
     * @param echo  how the coin fell for this shot. One coin per pull of the trigger, not per projectile or copy: with
     *              two Echoing Spells a shot is fired three times or once
     */
    public static ShotRules rules(List<String> taken, boolean echo, Moment moment) {
        int keen = PerkRun.count(taken, Perks.KEEN_STRIKES);
        int seeking = PerkRun.count(taken, Perks.SEEKING_SPELLS);
        int returning = PerkRun.count(taken, Perks.RETURNING_SPELLS);
        int forceful = PerkRun.count(taken, Perks.FORCEFUL_SPELLS);
        int focus = PerkRun.count(taken, Perks.STEADY_FOCUS);
        int ricochet = PerkRun.count(taken, Perks.RICOCHET);
        int swift = PerkRun.count(taken, Perks.SWIFT_SPELLS);
        int sight = PerkRun.count(taken, Perks.SIGHTLINE);
        boolean braced = taken.contains(Perks.BRACED_STANCE.id());
        int repeats = echo ? PerkRun.count(taken, Perks.ECHOING_SPELLS) : 0;

        // One ray, however many copies: it slows the staff once.
        int delay = FOCUS_DELAY * focus + (taken.contains(Perks.SEARING_RAY.id()) ? RAY_DELAY : 0);
        double power = Math.pow(FURY_DAMAGE, PerkRun.count(taken, Perks.BRITTLE_FURY))
                * (moment.nearlyDead ? Math.pow(DESPERATE_DAMAGE, PerkRun.count(taken, Perks.DESPERATE_POWER)) : 1.0);

        Mods start = Mods.NONE.addCrit(CRIT * keen + (moment.foeClose ? BOLD_CRIT * PerkRun.count(taken, Perks.BOLD_STRIKES) : 0.0)
                + moment.bonusCrit).addHoming(HOMING * seeking).scaleDamage(power);
        if (moment.fed) {
            start = start.addDamage(FED_DAMAGE);
        }
        double belly = BellyRules.damage(taken, moment.fullness);
        if (belly > 0.0) {
            start = start.addDamage(belly);
        }
        if (seeking > 0) {
            start = start.addPath(Path.SEEK_CLOSE);
        }
        if (returning + forceful + focus + ricochet + swift + sight + delay == 0 && !braced) {
            return new ShotRules(start, m -> m, 0, repeats);
        }
        double speed = Math.pow(RETURN_SPEED, returning) * Math.pow(SWIFT_SPEED, swift) * Math.pow(SIGHT_SPEED, sight)
                * (braced ? BRACED_SPEED : 1.0);
        return new ShotRules(start, m -> braced(m
                .scaleSpeed(speed)
                .addDamage(RETURN_DAMAGE * returning + FOCUS_DAMAGE * focus)
                .addSpread(FOCUS_SPREAD * focus + SIGHT_SPREAD * sight)
                .addLifetime(RETURN_LIFETIME * returning + BOUNCE_LIFETIME * ricochet)
                .addBounces(BOUNCES * ricochet)
                .addKnockback(KNOCKBACK * forceful)
                .addReturning(RETURN_PULL * returning)
                .addRecoil(FOCUS_RECOIL * focus), braced),
                delay, repeats);
    }

    private static Mods braced(Mods m, boolean braced) {
        return braced && m.recoil() > 0.0
                ? m.addRecoil(Math.max(0.0, m.recoil() * BRACED_RECOIL - BRACED_LESS) - m.recoil()) : m;
    }
}
