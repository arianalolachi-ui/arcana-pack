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
            new BoltParams(1.2, 28, 5.0, 0.012, 4, "flame").hurtsCaster()).delays(3, 0));
    public static final SpellDef ARCANE_ORB = reg(SpellDef.bolt("arcane_orb", "Arcane Orb", 30,
            new BoltParams(0.7, 50, 9.0, 0.0, 0, "arcane")).delays(6, 0));

    public static final SpellDef MAGIC_ARROW = reg(SpellDef.bolt("magic_arrow", "Magic Arrow", 15,
            new BoltParams(2.2, 18, 6.0, 0.004, 0, "arrow")).delays(2, 0).desc("A fast, hard-hitting arrow of light"));
    public static final SpellDef BOUNCING_BURST = reg(SpellDef.bolt("bouncing_burst", "Bouncing Burst", 8,
            new BoltParams(1.1, 60, 3.0, 0.01, 0, "bounce").bounce(10)).desc("Bounces off walls many times"));
    public static final SpellDef BOMB = reg(SpellDef.bolt("bomb", "Bomb", 25,
            new BoltParams(0.55, 60, 0.0, 0.04, 0, "bomb").bounce(6).explode(3.0, true).hurtsCaster()).delays(24, 0).uses(4)
            .desc("Rolls and bounces, then explodes"));
    public static final SpellDef CHAINSAW = reg(SpellDef.bolt("chainsaw", "Chainsaw", 1,
            new BoltParams(0.7, 2, 3.0, 0.0, 0, "saw").effect(BoltParams.Effect.DIG, 0.6)).resetCastDelay()
            .delays(0, -4).changes(m -> m.addSpread(4.0))
            .desc("Very short range; cuts blocks; removes the cast delay but adds spread"));
    public static final SpellDef DIGGING_BOLT = reg(SpellDef.bolt("digging_bolt", "Digging Bolt", 3,
            new BoltParams(1.4, 6, 0.0, 0.0, 0, "dig").effect(BoltParams.Effect.DIG, 1.3))
            .desc("Short range; digs out soft blocks"));
    public static final SpellDef TELEPORT_BOLT = reg(SpellDef.bolt("teleport_bolt", "Teleport Bolt", 30,
            new BoltParams(1.8, 40, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.TELEPORT, 0.0)).delays(4, 0)
            .desc("Teleports you to where it lands"));

    // ---- Projectiles with trigger ----
    public static final SpellDef SPARK_BOLT_TRIGGER = reg(SpellDef.triggerBolt("spark_bolt_trigger",
            "Spark Bolt with Trigger", 10, new BoltParams(1.6, 20, 3.0, 0.0, 0, "spark")));
    public static final SpellDef FIRE_BOLT_TRIGGER = reg(SpellDef.triggerBolt("fire_bolt_trigger",
            "Fire Bolt with Trigger", 20, new BoltParams(1.2, 28, 5.0, 0.012, 4, "flame").hurtsCaster())
            .delays(3, 0));
    public static final SpellDef SPARK_BOLT_TIMER = reg(SpellDef.timerBolt("spark_bolt_timer",
            "Spark Bolt with Timer", 10, new BoltParams(1.6, 20, 3.0, 0.0, 0, "spark")));

    // ---- Modifiers (draw the next spell and apply to every projectile of the shot) ----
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
    public static final SpellDef BOUNCE = reg(SpellDef.modifier("bounce", "Bounce", 0,
            m -> m.addBounces(10)).desc("Projectiles bounce off walls"));
    public static final SpellDef HOMING = reg(SpellDef.modifier("homing", "Homing", 40,
            m -> m.addHoming(1.0)).desc("Projectiles seek the nearest foe"));
    public static final SpellDef ACCELERATING_SHOT = reg(SpellDef.modifier("accelerating_shot", "Accelerating Shot", 20,
            m -> m.scaleSpeed(0.35).scaleAccel(1.12)).delays(3, 0).desc("Starts slow and keeps speeding up"));
    public static final SpellDef EXPLOSIVE_PROJECTILE = reg(SpellDef.modifier("explosive_projectile",
            "Explosive Projectile", 30, m -> m.addExplosion(1.5).scaleSpeed(0.75)).delays(8, 0)
            .desc("Projectiles explode where they hit"));
    public static final SpellDef CRITICAL_PLUS = reg(SpellDef.modifier("critical_plus", "Critical Plus", 5,
            m -> m.addCrit(0.15)).desc("+15% chance of a critical hit (5x damage)"));
    public static final SpellDef FIRE_TRAIL = reg(SpellDef.modifier("fire_trail", "Fire Trail", 10,
            m -> m.withFireTrail()).desc("Projectiles leave a trail of fire"));
    public static final SpellDef ADD_TRIGGER = reg(SpellDef.addTrigger("add_trigger", "Add Trigger", 10,
            TriggerKind.HIT).desc("The next projectile is free and casts the spell after it where it hits"));
    public static final SpellDef ADD_TIMER = reg(SpellDef.addTrigger("add_timer", "Add Timer", 20,
            TriggerKind.TIMER).desc("The next projectile is free and casts the spell after it a moment later"));
    public static final SpellDef ADD_MANA = reg(SpellDef.modifier("add_mana", "Add Mana", -30,
            m -> m).delays(4, 0).desc("Gives 30 mana"));

    // ---- Multicast ----
    public static final SpellDef DOUBLE_SPELL = reg(SpellDef.multicast("double_spell", "Double Spell", 2, 2)
            .delays(2, 0));
    public static final SpellDef TRIPLE_SPELL = reg(SpellDef.multicast("triple_spell", "Triple Spell", 5, 3)
            .delays(4, 0));
    public static final SpellDef QUADRUPLE_SPELL = reg(SpellDef.multicast("quadruple_spell", "Quadruple Spell", 7, 4)
            .delays(5, 0));
    public static final SpellDef DOUBLE_SCATTER = reg(SpellDef.scatter("double_scatter", "Double Scatter Spell", 0, 2,
            10.0).desc("Casts 2 spells at once, spread wider"));
    public static final SpellDef TRIPLE_SCATTER = reg(SpellDef.scatter("triple_scatter", "Triple Scatter Spell", 1, 3,
            20.0).desc("Casts 3 spells at once, spread wider"));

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
