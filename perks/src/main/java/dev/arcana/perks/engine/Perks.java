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
            "Your spells turn toward enemies they would only just miss."));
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

    // ---- Your staves (StaffTuning) ----
    public static final Perk DEEP_WELL = reg(Perk.stacking("deep_well", "Deep Well",
            "The staff in your hand gets far more mana, but loses half its slots.").once());
    public static final Perk BRISK_STAVES = reg(Perk.stacking("brisk_staves", "Brisk Staves",
            "The staves you carry cast and recharge faster.").once());
    public static final Perk ROOMY_STAVES = reg(Perk.stacking("roomy_staves", "Roomy Staves",
            "The staves you carry get one to three more slots.").once());
    public static final Perk CONSTANT_SPELL = reg(Perk.stacking("constant_spell", "Constant Spell",
            "The staff in your hand adds a random spell to every shot, for free.").once());
    public static final Perk ORDERLY_STAVES = reg(Perk.single("orderly_staves", "Orderly Staves",
            "No staff shuffles its spells any more.").forEveryone());
    public static final Perk ENDLESS_SPELLS = reg(Perk.single("endless_spells", "Endless Spells",
            "Spells no longer run out of uses, except a few of the strongest.").forEveryone());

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
    public static final Perk FAR_GRASP = reg(Perk.single("far_grasp", "Far Grasp",
            "Your kick picks up loose things from afar. Kick again to throw them."));
    public static final Perk LONG_FLIGHT = reg(Perk.stacking("long_flight", "Long Flight",
            "You can fly twice as long.").listed(1));
    public static final Perk HASTY_FLIGHT = reg(Perk.stacking("hasty_flight", "Hasty Flight",
            "You rise much faster, and fall faster too.").listed(1));
    public static final Perk STINGING_WAKE = reg(Perk.rare("stinging_wake", "Stinging Wake",
            "Flying leaves sparks behind that hurt whatever runs into them."));
    public static final Perk BATTLE_LIFT = reg(Perk.single("battle_lift", "Battle Lift",
            "Every enemy that dies near you gives back a second of flight."));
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

    // ---- Gold (GoldTuning) ----
    public static final Perk GOLDEN_TOUCH = reg(Perk.stacking("golden_touch", "Golden Touch",
            "Gold you pick up is worth twice as much."));
    public static final Perk SLY_PROFIT = reg(Perk.stacking("sly_profit", "Sly Profit",
            "Enemies that fire, water, a trap or each other kill for you pay twice as much again."));
    public static final Perk LASTING_GOLD = reg(Perk.single("lasting_gold", "Lasting Gold",
            "Gold on the ground no longer vanishes.").forEveryone());
    public static final Perk BLOOD_PRICE = reg(Perk.single("blood_price", "Blood Price",
            "Enemies you don't finish off yourself leave red gold, which also heals.").forEveryone());
    public static final Perk VOLATILE_GOLD = reg(Perk.rare("volatile_gold", "Volatile Gold",
            "Gold blows up when it is taken, touched by an enemy or left too long. It never hurts you.")
            .upTo(6).forEveryone());
    public static final Perk GOLD_LURE = reg(Perk.stacking("gold_lure", "Gold Lure",
            "Gold nearby comes to you.").upTo(6).listed(1));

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
