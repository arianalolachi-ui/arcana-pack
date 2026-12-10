package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of every spell. All numbers here are placeholders to tune in play, not values taken
 * from any other game. Later phases can load these from data files instead of code.
 */
public final class Spells {
    private static final Map<String, SpellDef> REGISTRY = new LinkedHashMap<>();

    private static SpellDef reg(SpellDef d) {
        REGISTRY.put(d.id(), d);
        return d;
    }

    // ---- Projectiles ----
    public static final SpellDef SPARK_BOLT = reg(SpellDef.bolt("spark_bolt", "Spark Bolt", 5,
            new BoltParams(1.6, 20, 3.0, 0.0, 0, "spark")));
    public static final SpellDef FIRE_BOLT = reg(SpellDef.bolt("fire_bolt", "Fire Bolt", 12,
            new BoltParams(1.2, 28, 5.0, 0.012, 4, "flame")).delays(3, 0));
    public static final SpellDef ARCANE_ORB = reg(SpellDef.bolt("arcane_orb", "Arcane Orb", 30,
            new BoltParams(0.7, 50, 9.0, 0.0, 0, "arcane")).delays(6, 0));

    // ---- Projectiles with trigger ----
    public static final SpellDef SPARK_BOLT_TRIGGER = reg(SpellDef.triggerBolt("spark_bolt_trigger",
            "Spark Bolt with Trigger", 10, new BoltParams(1.6, 20, 3.0, 0.0, 0, "spark")));
    public static final SpellDef FIRE_BOLT_TRIGGER = reg(SpellDef.triggerBolt("fire_bolt_trigger",
            "Fire Bolt with Trigger", 20, new BoltParams(1.2, 28, 5.0, 0.012, 4, "flame")).delays(3, 0));

    // ---- Modifiers (apply to the next spell drawn) ----
    public static final SpellDef SPEED_UP = reg(SpellDef.modifier("speed_up", "Speed Up", 3,
            m -> m.scaleSpeed(2.0)).delays(-2, 0));
    public static final SpellDef DAMAGE_PLUS = reg(SpellDef.modifier("damage_plus", "Damage Plus", 5,
            m -> m.addDamage(3.0)).delays(2, 0));
    public static final SpellDef HEAVY_SHOT = reg(SpellDef.modifier("heavy_shot", "Heavy Shot", 7,
            m -> m.addDamage(5.0).scaleSpeed(0.6)).delays(3, 0));
    public static final SpellDef PIERCING_SHOT = reg(SpellDef.modifier("piercing_shot", "Piercing Shot", 8,
            m -> m.addPierce(2)).delays(2, 0));
    public static final SpellDef REDUCE_SPREAD = reg(SpellDef.modifier("reduce_spread", "Reduce Spread", 1,
            m -> m.addSpread(-6.0)).delays(-1, 0));
    public static final SpellDef EXTENDED_RANGE = reg(SpellDef.modifier("extended_range", "Extended Range", 1,
            m -> m.scaleLifetime(2.0)).delays(1, 0));

    // ---- Multicast ----
    public static final SpellDef DOUBLE_SPELL = reg(SpellDef.multicast("double_spell", "Double Spell", 2, 2)
            .delays(2, 0));
    public static final SpellDef TRIPLE_SPELL = reg(SpellDef.multicast("triple_spell", "Triple Spell", 5, 3)
            .delays(4, 0));

    private Spells() {
    }

    /** The spell with this id, or null. */
    public static SpellDef get(String id) {
        return REGISTRY.get(id);
    }

    public static Collection<SpellDef> all() {
        return REGISTRY.values();
    }

    public static List<String> ids() {
        return List.copyOf(REGISTRY.keySet());
    }

    /** Turns saved slot ids into a deck. Empty slots ("") and unknown ids are skipped. */
    public static List<SpellDef> deck(List<String> slotIds) {
        List<SpellDef> deck = new ArrayList<>();
        for (String id : slotIds) {
            if (id == null || id.isEmpty()) {
                continue;
            }
            SpellDef d = REGISTRY.get(id);
            if (d != null) {
                deck.add(d);
            }
        }
        return deck;
    }
}
