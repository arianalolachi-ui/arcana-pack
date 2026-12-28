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

    // ---- You ----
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
