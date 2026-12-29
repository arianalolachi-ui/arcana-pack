package dev.arcana.perks.engine;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every perk in the game so far. Which Noita perk each one answers to, and what is still missing, is listed in
 * docs/PERKS.md. Names, texts and numbers are ours.
 */
public final class Perks {
    private static final Map<String, Perk> ALL = new LinkedHashMap<>();

    private Perks() {
    }

    // ---- Your shots (PerkShots) ----
    public static final Perk KEEN_STRIKES = reg(Perk.stacking("keen_strikes", "Keen Strikes",
            "Your spells land critical hits more often."));
    public static final Perk SEEKING_SPELLS = reg(Perk.single("seeking_spells", "Seeking Spells",
            "Your spells bend a little toward enemies."));
    public static final Perk RETURNING_SPELLS = reg(Perk.single("returning_spells", "Returning Spells",
            "Your spells curve back to you. They are quicker and hit harder too."));
    public static final Perk FORCEFUL_SPELLS = reg(Perk.rare("forceful_spells", "Forceful Spells",
            "Your spells push enemies away harder."));
    public static final Perk STEADY_FOCUS = reg(Perk.rare("steady_focus", "Steady Focus",
            "Your spells hit harder and spread less, but you cast a little slower."));
    public static final Perk RICOCHET = reg(Perk.single("ricochet", "Ricochet",
            "Your spells bounce off walls and last longer."));
    public static final Perk SWIFT_SPELLS = reg(Perk.single("swift_spells", "Swift Spells",
            "Your spells fly much faster."));
    public static final Perk ECHOING_SPELLS = reg(Perk.stacking("echoing_spells", "Echoing Spells",
            "Half of your shots fire twice. Projectiles hurt you more."));
    public static final Perk SIGHTLINE = reg(Perk.rare("sightline", "Sightline",
            "A line shows where your staff points. Spells get there sooner and closer to it."));

    public static final Perk BRITTLE_FURY = reg(Perk.rare("brittle_fury", "Brittle Fury",
            "Your spells do five times the damage and blast wider, but you never have more than 50 health.").upTo(2));
    public static final Perk DESPERATE_POWER = reg(Perk.rare("desperate_power", "Desperate Power",
            "Your spells do three times the damage while you are nearly dead."));
    public static final Perk SEARING_RAY = reg(Perk.rare("searing_ray", "Searing Ray",
            "A short ray burns out of your staff all the time and cuts through stone. You cast slower.").upTo(5));
    public static final Perk COPYCAT_SPIRIT = reg(Perk.stacking("copycat_spirit", "Copycat Spirit",
            "A grumpy spirit floats beside you. When you cast, it repeats a spell it saw."));

    // ---- You ----
    public static final Perk STOUT_HEART = reg(Perk.stacking("stout_heart", "Stout Heart",
            "Your maximum health grows by half.").listed(3).once());
    public static final Perk LAST_THREAD = reg(Perk.single("last_thread", "Last Thread",
            "A deadly blow leaves you at 1 health, unless that was all you had."));
    public static final Perk SECOND_WIND = reg(Perk.rare("second_wind", "Second Wind",
            "The next time you die you get straight back up, with 100 health.").once());
    public static final Perk STARTLED_BLINK = reg(Perk.single("startled_blink", "Startled Blink",
            "Damage is a fifth lower, but every hit sends you somewhere else nearby."));
    public static final Perk SHORT_FUSE = reg(Perk.rare("short_fuse", "Short Fuse",
            "Whenever something hurts you, you blow up without harm to yourself. Explosions hurt you a quarter less."));
    public static final Perk DEEP_BREATH = reg(Perk.rare("deep_breath", "Deep Breath",
            "You never run out of air, and water hardly slows you."));
    public static final Perk HEAVY_BOOTS = reg(Perk.stacking("heavy_boots", "Heavy Boots",
            "Your kick really hurts, and sends things flying.").listed(1));
    public static final Perk OWL_EYES = reg(Perk.single("owl_eyes", "Owl Eyes",
            "The dark hides nothing from you."));
    public static final Perk STAFF_SENSE = reg(Perk.single("staff_sense", "Staff Sense",
            "Blue marks around the crosshair point to staves nearby."));
    public static final Perk ITEM_SENSE = reg(Perk.single("item_sense", "Item Sense",
            "Yellow marks around the crosshair point to items nearby."));
    public static final Perk FLEET_FEET = reg(Perk.stacking("fleet_feet", "Fleet Feet",
            "You move much faster."));
    public static final Perk UNSHAKEN = reg(Perk.single("unshaken", "Unshaken",
            "Nothing knocks you back."));
    public static final Perk FIREPROOF = reg(Perk.single("fireproof", "Fireproof",
            "Fire doesn't hurt you. Lava still does."));
    public static final Perk BLASTPROOF = reg(Perk.single("blastproof", "Blastproof",
            "Explosions don't hurt you."));

    // ---- The altars (PerkRun) ----
    public static final Perk WIDER_CHOICE = reg(Perk.stacking("wider_choice", "Wider Choice",
            "Every altar from now on offers one more perk.").upTo(5).listed(3).forEveryone());
    public static final Perk LUCKY_ALTARS = reg(Perk.rare("lucky_altars", "Lucky Altars",
            "When you take a perk, the others may stay. Each copy halves the chance that they vanish.")
            .upTo(6).forEveryone());
    public static final Perk BLIND_BARGAIN = reg(Perk.stacking("blind_bargain", "Blind Bargain",
            "Gives you two perks at once. You don't get to see them first.").once());

    private static Perk reg(Perk p) {
        if (ALL.put(p.id(), p) != null) {
            throw new IllegalStateException("Two perks called " + p.id());
        }
        return p;
    }

    /** The perk with this id, or null (an unknown one may still sit in an older world). */
    public static Perk get(String id) {
        return ALL.get(id);
    }

    public static Collection<Perk> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }
}
