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
    public static final Perk INSULATED = reg(Perk.single("insulated", "Insulated",
            "Lightning and shocks don't hurt you. The blast lightning ends in still does."));
    public static final Perk POCKET_BOMBS = reg(Perk.single("pocket_bombs", "Pocket Bombs",
            "Hold a loose bomb spell in your hand to throw it without a staff."));

    // ---- Enemies (FoeRules) ----
    public static final Perk IRON_HIDE = reg(Perk.single("iron_hide", "Iron Hide",
            "Blows and bites do nothing to you."));
    public static final Perk UNSEEN = reg(Perk.single("unseen", "Unseen",
            "Enemies overlook you until you cast, kick, get hurt or get wet."));
    public static final Perk FOE_SENSE = reg(Perk.single("foe_sense", "Foe Sense",
            "Red marks around the crosshair point to enemies nearby."));
    public static final Perk BOLD_STRIKES = reg(Perk.rare("bold_strikes", "Bold Strikes",
            "While an enemy is close, your spells are far more likely to hit critically.").upTo(3));
    public static final Perk BARBED_AURA = reg(Perk.single("barbed_aura", "Barbed Aura",
            "Enemies beside you are hurt, and the more so the worse you are off."));
    public static final Perk BURSTING_FOES = reg(Perk.single("bursting_foes", "Bursting Foes",
            "Enemies you kill blow up. Explosions don't hurt you."));
    public static final Perk RESTLESS_DEAD = reg(Perk.rare("restless_dead", "Restless Dead",
            "Enemies that die near you leave a ghost that hurts the others."));
    public static final Perk SOWN_DISCORD = reg(Perk.stacking("sown_discord", "Sown Discord",
            "Enemies of different kinds fight each other more.").forEveryone());
    public static final Perk COMMON_CAUSE = reg(Perk.stacking("common_cause", "Common Cause",
            "Enemies of different kinds leave each other in peace.").forEveryone());
    public static final Perk LASHING_GRUDGE = reg(Perk.rare("lashing_grudge", "Lashing Grudge",
            "Whoever hurts you from nearby is lashed. Shots hurt you a quarter less."));
    public static final Perk RETURN_TO_SENDER = reg(Perk.rare("return_to_sender", "Return to Sender",
            "A shot that hits you flies back twice as strong. Shots and explosions hurt you a fifth less."));

    // ---- Shots in the air (WardRules) ----
    public static final Perk ARCANE_BUBBLE = reg(Perk.stacking("arcane_bubble", "Arcane Bubble",
            "A bubble around you stops a few shots, then has to recharge.").upTo(WardRules.Bubble.MOST));
    public static final Perk WARDING_AURA = reg(Perk.rare("warding_aura", "Warding Aura",
            "Shots near you are pushed away, your own included. One that still hits hurts a quarter more."));
    public static final Perk WARDING_GAZE = reg(Perk.rare("warding_gaze", "Warding Gaze",
            "Shots near you are pushed away hard, but only where you look."));
    public static final Perk GUARDED_BACK = reg(Perk.single("guarded_back", "Guarded Back",
            "Shots close behind your back vanish."));
    public static final Perk THICK_AIR = reg(Perk.rare("thick_air", "Thick Air",
            "Every shot near you is slower, your own included."));
    public static final Perk SLIPSTREAM = reg(Perk.stacking("slipstream", "Slipstream",
            "Shots tend to jump past you. Those that hit, and explosions, hurt a third more."));
    public static final Perk FAMISHED_SPIRIT = reg(Perk.stacking("famished_spirit", "Famished Spirit",
            "A spirit swallows an enemy shot every few seconds, and your spells hurt more for a while.").upTo(5));
    public static final Perk SIDESTEP = reg(Perk.single("sidestep", "Sidestep",
            "When a shot is about to hit you, you are suddenly somewhere else. Then it needs two seconds."));

    // ---- Friends, and a body that changes (AllyRules) ----
    public static final Perk BRACED_STANCE = reg(Perk.single("braced_stance", "Braced Stance",
            "Casting hardly pushes you back. Your spells fly a little slower."));
    public static final Perk FIRST_IMPRESSIONS = reg(Perk.rare("first_impressions", "First Impressions",
            "The first few shots of a staff heal you, as long as you have never changed its spells."));
    public static final Perk VENGEFUL_VERMIN = reg(Perk.single("vengeful_vermin", "Vengeful Vermin",
            "When you are hurt, rats may jump out and take your side. Wild rats don't bother you."));
    public static final Perk QUEASY_VERMIN = reg(Perk.single("queasy_vermin", "Queasy Vermin",
            "When you are sick, rats may come up and fight for you. Other rats leave you alone. Here is a flask of ooze to drink."));
    public static final Perk TEEMING_CARCASSES = reg(Perk.rare("teeming_carcasses", "Teeming Carcasses",
            "Rats may crawl out of dead enemies and take your side. Wild rats don't bother you.").upTo(5));
    public static final Perk SPROUTING_DEAD = reg(Perk.single("sprouting_dead", "Sprouting Dead",
            "Friendly mushrooms may sprout from dead enemies and join the fight."));
    public static final Perk OOZE_GARDEN = reg(Perk.single("ooze_garden", "Ooze Garden",
            "Ooze near you sprouts into friendly mushrooms. Here is a flask of it."));
    public static final Perk RESTLESS_SPORES = reg(Perk.rare("restless_spores", "Restless Spores",
            "While enemies are close, spines and bursting pods shoot out of you.").upTo(3));
    public static final Perk WEAVERS_COMPANY = reg(Perk.single("weavers_company", "Weaver's Company",
            "A spider keeps you company and bites what comes near you."));
    public static final Perk LITTLE_HELPERS = reg(Perk.stacking("little_helpers", "Little Helpers",
            "A small creature joins you after every rest room.").upTo(10));
    public static final Perk SKYFALL_STONE = reg(Perk.stacking("skyfall_stone", "Skyfall Stone",
            "A stone drops at your feet. Kick it and get away: a beam comes down on it from the sky.").once());
    public static final Perk MANY_LEGS = reg(Perk.rare("many_legs", "Many Legs",
            "You grow legs that run faster, hold on to walls and strike at enemies.").upTo(3));
    /** Never in the offer list: altars show it once there is nothing else left. */
    public static final Perk LONG_LEGS = reg(Perk.rare("long_legs", "Long Legs",
            "You grow long legs that run faster, hold on to walls and strike at enemies.").listed(0));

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

    // ---- Materials and stains (MatterRules) ----
    public static final Perk SHEDDING_CLOAK = reg(Perk.rare("shedding_cloak", "Shedding Cloak",
            "Stains wear off you twice as fast.").upTo(8));
    public static final Perk SPOTLESS_GUARD = reg(Perk.rare("spotless_guard", "Spotless Guard",
            "While nothing stains you, everything hurts you only half as much."));
    public static final Perk BLIGHTPROOF = reg(Perk.single("blightproof", "Blightproof",
            "Poisonous sludge, gas and rock can't hurt you."));
    public static final Perk OOZE_VEINS = reg(Perk.rare("ooze_veins", "Ooze Veins",
            "You bleed ooze, and it doesn't slow you. Shots hurt you a quarter less."));
    public static final Perk OIL_VEINS = reg(Perk.single("oil_veins", "Oil Veins",
            "You bleed oil. Fire doesn't hurt you."));
    public static final Perk FUME_VEINS = reg(Perk.single("fume_veins", "Fume Veins",
            "You bleed fumes that burn, fall more softly, and poison can't hurt you."));
    public static final Perk RED_TIDE = reg(Perk.stacking("red_tide", "Red Tide",
            "Everything bleeds five times as much.").listed(1).forEveryone());
    public static final Perk BLOOD_DRINKER = reg(Perk.single("blood_drinker", "Blood Drinker",
            "Drinking blood heals you: crouch in it, or use a flask. You have a quarter less health at most."));
    public static final Perk FULL_BELLY = reg(Perk.single("full_belly", "Full Belly",
            "Your spells hurt more the fuller you are, but an empty stomach costs you health. Blood and ooze fill it."));
    public static final Perk CAST_IRON_GUT = reg(Perk.single("cast_iron_gut", "Cast-Iron Gut",
            "Nothing you drink does you any harm."));
    public static final Perk FROST_STEP = reg(Perk.single("frost_step", "Frost Step",
            "Liquids around you freeze and flames go out. Fire doesn't hurt you."));
    public static final Perk DUSTBANE = reg(Perk.single("dustbane", "Dustbane",
            "Loose sand, earth, rubble and powder around you crumble away."));
    public static final Perk KINDLED_AIR = reg(Perk.single("kindled_air", "Kindled Air",
            "Fumes and poisonous gas near you catch fire."));
    public static final Perk HARVEST = reg(Perk.single("harvest", "Harvest",
            "When an enemy dies near you, your staves refill much faster for a while."));
    public static final Perk WORMSONG = reg(Perk.rare("wormsong", "Wormsong",
            "Worms hear you from much farther away, and come."));
    public static final Perk WORMSBANE = reg(Perk.single("wormsbane", "Wormsbane",
            "Worms flee from you, and none of them digs tunnels any more."));
    public static final Perk STORM_WITHIN = reg(Perk.single("storm_within", "Storm Within",
            "You charge metal and liquids near you. Lightning and shocks don't hurt you."));

    // ---- The descent: these work in the world mod, which looks for them ----
    public static final Perk POCKET_WORKSHOP = reg(Perk.single("pocket_workshop", "Pocket Workshop",
            "You can change your staves anywhere."));
    public static final Perk SEALED_STAVES = reg(Perk.single("sealed_staves", "Sealed Staves",
            "You can't change your staves any more. One in five enemies leaves red gold, which heals."));
    public static final Perk FULLER_SHELVES = reg(Perk.stacking("fuller_shelves", "Fuller Shelves",
            "Every shop from now on has one more thing to offer.").upTo(5).forEveryone());
    public static final Perk NEW_HORIZONS = reg(Perk.single("healthy_exploration", "New Horizons",
            "The first time you enter an area, you heal."));
    public static final Perk HEARTY_FINDS = reg(Perk.rare("stronger_hearts", "Hearty Finds",
            "Hearts you find in the caves give more health.").upTo(9).forEveryone());
    public static final Perk QUIET_HEAVENS = reg(Perk.single("peace_with_gods", "Quiet Heavens",
            "You can break a rest room and no guardian comes. Those already here change sides.").forEveryone());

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
