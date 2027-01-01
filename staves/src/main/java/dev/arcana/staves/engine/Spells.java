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

    private static SpellDef passive(String id, String name, String text) {
        return SpellDef.modifier(id, name, 0, m -> m).as(SpellKind.PASSIVE).desc(text);
    }

    /** @param tone half tones, 0 to 24, as Minecraft's note blocks count them */
    private static SpellDef note(String kind, String word, String id, String name, int tone) {
        return SpellDef.bolt(kind + "_" + id, word + ": " + name, 1,
                new BoltParams(1.0, 4, 0.0, 0.0, 0, "note_" + kind + "_" + tone).flight(Flight::ghostly))
                .as(SpellKind.OTHER).delays(5, 0).desc("A single note, and nothing else");
    }

    private static SpellDef tint(String id, String name, Tint tint, String text) {
        return SpellDef.modifier(id, name, 0, m -> m.withTint(tint)).delays(-3, 0).desc(text);
    }

    /** Turns every other bolt within 48 blocks into what another spell casts. */
    private static SpellDef turn(String id, String name, int mana, SpellDef into) {
        return SpellDef.bolt(id, name, mana, new BoltParams(0.0, 1, 0.0, 0.0, 0, "hex").area(Area.Kind.TURN, 48.0, 1, 0.0)
                .shards(1, into.bolt()).flight(Flight::ghostly)).as(SpellKind.UTILITY);
    }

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
            new BoltParams(0.55, 60, 0.0, 0.04, 0, "bomb").explode(3.0, true).hurtsCaster().flight(Flight::resting))
            .delays(24, 0).uses(4)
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

    // ---- More projectiles, first batch (docs/SPELLS.md says which Noita spell each one stands for) ----
    public static final SpellDef HAMMER_BOLT = reg(SpellDef.bolt("hammer_bolt", "Hammer Bolt", 28,
            new BoltParams(1.5, 16, 13.0, 0.0, 0, "hammer").flight(f -> f.knockback(0.6))).delays(4, 0)
            .changes(m -> m.addSpread(3.0)).desc("Hits hard and shoves what it hits"));
    public static final SpellDef HAMMER_BOLT_TRIGGER = reg(HAMMER_BOLT.with(TriggerKind.HIT, 1,
            "hammer_bolt_trigger", "Hammer Bolt with Trigger", 38));
    public static final SpellDef HAMMER_BOLT_TIMER = reg(HAMMER_BOLT.with(TriggerKind.TIMER, 1,
            "hammer_bolt_timer", "Hammer Bolt with Timer", 38));
    public static final SpellDef CRACKLE = reg(SpellDef.bolt("crackle", "Crackle", 4,
            new BoltParams(1.0, 9, 7.0, 0.0, 0, "crackle").bounce(6).flight(f -> f.accel(0.88).knockback(0.1)))
            .delays(-1, 0).changes(m -> m.addSpread(5.0)).desc("Quick and strong, but it dies out close by"));
    public static final SpellDef CRACKLE_TIMER = reg(CRACKLE.with(TriggerKind.TIMER, 1,
            "crackle_timer", "Crackle with Timer", 9));
    public static final SpellDef BIG_CRACKLE = reg(SpellDef.bolt("big_crackle", "Big Crackle", 22,
            new BoltParams(1.4, 11, 12.0, 0.0, 0, "crackle").bounce(6)
                    .flight(f -> f.accel(0.88).size(0.1).knockback(0.15)))
            .delays(-1, 0).changes(m -> m.addSpread(6.0)).desc("A Crackle that reaches further and hits harder"));
    public static final SpellDef BIG_CRACKLE_TIMER = reg(BIG_CRACKLE.with(TriggerKind.TIMER, 1,
            "big_crackle_timer", "Big Crackle with Timer", 27));
    public static final SpellDef WILD_CRACKLE = reg(SpellDef.bolt("wild_crackle", "Wild Crackle", 36,
            new BoltParams(1.8, 13, 16.0, 0.0, 0, "crackle").bounce(6)
                    .flight(f -> f.accel(0.88).size(0.2).knockback(0.2)))
            .delays(-2, 0).changes(m -> m.addSpread(8.0)).desc("The strongest Crackle, and the least precise"));
    public static final SpellDef WILD_CRACKLE_TIMER = reg(WILD_CRACKLE.with(TriggerKind.TIMER, 1,
            "wild_crackle_timer", "Wild Crackle with Timer", 41));
    public static final SpellDef DRIFT_BUBBLE = reg(SpellDef.bolt("drift_bubble", "Drift Bubble", 5,
            new BoltParams(0.55, 36, 5.0, 0.0, 0, "bubble").bounce(12).flight(f -> f.accel(0.985).size(0.1)))
            .delays(-2, 0).desc("A slow bubble that bounces off everything"));
    public static final SpellDef DRIFT_BUBBLE_TRIGGER = reg(DRIFT_BUBBLE.with(TriggerKind.HIT, 1,
            "drift_bubble_trigger", "Drift Bubble with Trigger", 15));
    public static final SpellDef SKIPPING_ORB = reg(SpellDef.bolt("skipping_orb", "Skipping Orb", 20,
            new BoltParams(1.0, 140, 9.0, 0.0, 0, "skip").bounce(5).flight(f -> f.accel(0.995).size(0.1).knockback(0.3)))
            .delays(4, 0).desc("Flies on and on, off up to five walls"));
    public static final SpellDef SKIPPING_ORB_TIMER = reg(SKIPPING_ORB.with(TriggerKind.TIMER, 1,
            "skipping_orb_timer", "Skipping Orb with Timer", 45));
    public static final SpellDef SPLINTER_VOLLEY = reg(SpellDef.bolt("splinter_volley", "Splinter Volley", 25,
            new BoltParams(1.2, 30, 5.0, 0.0, 0, "splinter").bounce(1).flight(f -> f.accel(0.98).volley(3, 14.0)))
            .delays(3, 0).desc("Three splinters at once"));
    public static final SpellDef GUST = reg(SpellDef.bolt("gust", "Gust", 5,
            new BoltParams(0.9, 16, 5.0, 0.0, 0, "gust").flight(f -> f.accel(0.95).size(0.3).knockback(1.8)))
            .delays(1, 0).desc("A push of air that throws creatures back"));
    public static final SpellDef QUARREL = reg(SpellDef.bolt("quarrel", "Quarrel", 14,
            new BoltParams(1.3, 120, 10.0, 0.012, 0, "quarrel").bounce(1).flight(f -> f.accel(0.995).knockback(0.3)))
            .delays(4, 0).changes(m -> m.addSpread(-10.0)).desc("A plain arrow that flies far and true"));
    public static final SpellDef SUN_LANCE = reg(SpellDef.bolt("sun_lance", "Sun Lance", 32,
            new BoltParams(0.7, 80, 35.0, 0.0, 0, "lance").flight(f -> f.accel(1.03).size(0.15).knockback(0.5)))
            .delays(8, 0).changes(m -> m.addSpread(-10.0)).desc("A heavy spear of light that picks up speed"));
    public static final SpellDef DRIFTING_SEED = reg(SpellDef.bolt("drifting_seed", "Drifting Seed", 9,
            new BoltParams(0.6, 120, 5.0, 0.0, 0, "seed").bounce(1).flight(f -> f.accel(0.97).homing(0.8)))
            .delays(1, 0).changes(m -> m.addSpread(15.0)).desc("Floats about until it finds a foe"));
    public static final SpellDef SPARK_BOLT_TWIN = reg(SPARK_BOLT_TRIGGER.with(TriggerKind.HIT, 2,
            "spark_bolt_twin", "Spark Bolt with Twin Trigger", 15).delays(1, 0).desc("Casts the next two spells"));
    public static final SpellDef MAGIC_ARROW_TRIGGER = reg(MAGIC_ARROW.with(TriggerKind.HIT, 1,
            "magic_arrow_trigger", "Magic Arrow with Trigger", 26));
    public static final SpellDef MAGIC_ARROW_TIMER = reg(MAGIC_ARROW.with(TriggerKind.TIMER, 1,
            "magic_arrow_timer", "Magic Arrow with Timer", 26));
    public static final SpellDef ARCANE_ORB_TRIGGER = reg(ARCANE_ORB.with(TriggerKind.HIT, 1,
            "arcane_orb_trigger", "Arcane Orb with Trigger", 48));
    public static final SpellDef ARCANE_ORB_TIMER = reg(ARCANE_ORB.with(TriggerKind.TIMER, 1,
            "arcane_orb_timer", "Arcane Orb with Timer", 48));

    // ---- Second batch: things that lie, fall and go off ----
    public static final SpellDef BLAST_STICK = reg(SpellDef.bolt("blast_stick", "Blast Stick", 45,
            new BoltParams(1.0, 26, 0.0, 0.04, 0, "stick").explode(2.5, true).hurtsCaster().flight(Flight::resting))
            .delays(12, 0).uses(14).desc("Thrown further than a bomb, and quicker to go off"));
    public static final SpellDef GLIMMER_CHARGE = reg(SpellDef.bolt("glimmer_charge", "Glimmer Charge", 60,
            new BoltParams(1.0, 26, 0.0, 0.04, 0, "glimmer").explode(1.6, true).hurtsCaster().flight(Flight::resting)
                    .shards(10, new BoltParams(0.8, 16, 6.0, 0.01, 0, "glimmer").bounce(1).flight(f -> f.accel(0.95))))
            .delays(12, 0).uses(14).desc("Bursts into a shower of glowing slivers"));
    public static final SpellDef PRESSURE_CRYSTAL = reg(SpellDef.bolt("pressure_crystal", "Pressure Crystal", 20,
            new BoltParams(0.6, 1200, 0.0, 0.04, 0, "crystal").explode(3.0, true).hurtsCaster().flight(Flight::resting)
                    .area(Area.Kind.TRIP, 2.2, 4, 0.0)).delays(8, 0).uses(14)
            .desc("Lies in wait and explodes when anyone comes near, you too"));
    public static final SpellDef PRESSURE_CRYSTAL_END = reg(PRESSURE_CRYSTAL.with(TriggerKind.EXPIRE, 1,
            "pressure_crystal_end", "Pressure Crystal with End Trigger", 24));
    public static final SpellDef SLEEPING_CRYSTAL = reg(SpellDef.bolt("sleeping_crystal", "Sleeping Crystal", 20,
            new BoltParams(0.6, 2400, 0.0, 0.04, 0, "sleeper").explode(3.3, true).hurtsCaster().flight(Flight::resting)
                    .area(Area.Kind.DORMANT, 0.0, 4, 0.0)).delays(8, 0).uses(18)
            .desc("Explodes only when another blast or a Wake-up Call reaches it"));
    public static final SpellDef SLEEPING_CRYSTAL_END = reg(SLEEPING_CRYSTAL.with(TriggerKind.EXPIRE, 1,
            "sleeping_crystal_end", "Sleeping Crystal with End Trigger", 24));
    public static final SpellDef WAKE_UP_CALL = reg(SpellDef.bolt("wake_up_call", "Wake-up Call", 40,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "glimmer").effect(BoltParams.Effect.DETONATE, 24.0)
                    .flight(Flight::ghostly)).desc("Sets off every crystal of yours nearby"));
    public static final SpellDef COMET_DART = reg(SpellDef.bolt("comet_dart", "Comet Dart", 65,
            new BoltParams(0.25, 110, 25.0, 0.0, 0, "comet").explode(2.0, true).hurtsCaster()
                    .flight(f -> f.accel(1.06).knockback(0.6))).delays(18, 0).uses(10)
            .desc("Starts slow, ends fast, explodes"));
    public static final SpellDef COMET = reg(SpellDef.bolt("comet", "Comet", 88,
            new BoltParams(0.25, 110, 32.0, 0.0, 0, "comet").explode(3.2, true).hurtsCaster()
                    .flight(f -> f.accel(1.06).size(0.15).knockback(0.8))).delays(27, 0).uses(8)
            .desc("A larger Comet Dart"));
    public static final SpellDef GREAT_COMET = reg(SpellDef.bolt("great_comet", "Great Comet", 118,
            new BoltParams(0.25, 110, 40.0, 0.0, 0, "comet").explode(4.2, true).hurtsCaster()
                    .flight(f -> f.accel(1.06).size(0.3).knockback(1.0))).delays(36, 0).uses(6)
            .desc("The largest of the comets. Keep your distance"));
    public static final SpellDef GREAT_FIRE_BOLT = reg(SpellDef.bolt("great_fire_bolt", "Great Fire Bolt", 75,
            new BoltParams(1.1, 70, 14.0, 0.02, 6, "flame").bounce(2).explode(2.6, true).hurtsCaster()
                    .flight(f -> f.size(0.15).knockback(0.4))).delays(15, 0).uses(20)
            .desc("A fire bolt that bounces and explodes"));
    public static final SpellDef VAST_FIRE_BOLT = reg(SpellDef.bolt("vast_fire_bolt", "Vast Fire Bolt", 95,
            new BoltParams(1.1, 70, 20.0, 0.02, 8, "flame").bounce(2).explode(3.6, true).hurtsCaster()
                    .flight(f -> f.size(0.3).knockback(0.6))).delays(24, 0).uses(16)
            .desc("The largest fire bolt"));
    public static final SpellDef EMBER_DROP = reg(SpellDef.bolt("ember_drop", "Ember Drop", 70,
            new BoltParams(0.3, 100, 16.0, 0.045, 6, "flame").explode(2.8, true).hurtsCaster()
                    .flight(f -> f.size(0.2))).delays(14, 0).uses(30)
            .desc("Drops almost at your feet: made for ledges"));
    public static final SpellDef RISING_FLAME = reg(SpellDef.bolt("rising_flame", "Rising Flame", 45,
            new BoltParams(1.1, 60, 11.0, -0.025, 5, "flame").bounce(3).explode(1.6, true).hurtsCaster())
            .delays(10, 0).uses(24).desc("A fire bolt that falls upward"));
    public static final SpellDef EMBER_FLASK = reg(SpellDef.bolt("ember_flask", "Ember Flask", 10,
            new BoltParams(0.55, 30, 4.0, 0.02, 5, "flame").explode(0.9, true).hurtsCaster())
            .desc("A short toss of fire that catches where it lands"));
    public static final SpellDef FALLING_STAR = reg(SpellDef.bolt("falling_star", "Falling Star", 140,
            new BoltParams(0.8, 80, 30.0, 0.01, 8, "star").explode(4.6, true)
                    .flight(f -> f.size(0.6).knockback(1.2))).delays(20, 0).uses(10)
            .desc("A burning rock the size of a cart"));
    public static final SpellDef HALLOWED_BOMB = reg(SpellDef.bolt("hallowed_bomb", "Hallowed Bomb", 280,
            new BoltParams(0.5, 60, 0.0, 0.04, 0, "hallowed").explode(6.2, true).hurtsCaster().flight(Flight::resting))
            .delays(14, 27).uses(2).desc("Run"));
    public static final SpellDef CATACLYSM = reg(SpellDef.bolt("cataclysm", "Cataclysm", 200,
            new BoltParams(0.7, 120, 60.0, 0.0, 10, "star").explode(7.0, true).hurtsCaster()
                    .flight(f -> f.size(0.4).knockback(1.5))).delays(7, 200).uses(1)
            .desc("One shot. Nothing near it stays"));

    // ---- Third batch: pulls and pushes, discs, lightning, rays, and bolts that do something else on a hit ----
    public static final SpellDef HUNGRY_VOID = reg(SpellDef.bolt("hungry_void", "Hungry Void", 170,
            new BoltParams(0.09, 40, 0.0, 0.0, 0, "void").area(Area.Kind.PULL, 16.0, 2, 0.16).eats(1.4, 2)
                    .flight(Flight::ghostly)).delays(26, 0).uses(3).alwaysLimited()
            .desc("Drifts through anything, swallows the ground and drags everyone in"));
    public static final SpellDef HUNGRY_VOID_END = reg(HUNGRY_VOID.with(TriggerKind.EXPIRE, 1,
            "hungry_void_end", "Hungry Void with End Trigger", 190));
    public static final SpellDef OVERFLOWING_STAR = reg(SpellDef.bolt("overflowing_star", "Overflowing Star", 170,
            new BoltParams(0.09, 40, 0.0, 0.0, 0, "overflow").area(Area.Kind.PUSH, 16.0, 2, 0.16).eats(1.4, 2)
                    .flight(Flight::ghostly)).delays(26, 0).uses(3).alwaysLimited()
            .desc("The Hungry Void turned inside out: drives everything away"));
    public static final SpellDef SAW_DISC = reg(SpellDef.bolt("saw_disc", "Saw Disc", 20,
            new BoltParams(0.9, 60, 12.0, 0.01, 0, "disc").bounce(2).flight(f -> f.knockback(0.3).recklessly()))
            .delays(3, 0).changes(m -> m.addSpread(2.0)).desc("Bounces. It doesn't care who threw it"));
    public static final SpellDef GREAT_SAW_DISC = reg(SpellDef.bolt("great_saw_disc", "Great Saw Disc", 38,
            new BoltParams(0.55, 70, 18.0, 0.0, 0, "disc").bounce(2).eats(0.5, 1)
                    .flight(f -> f.size(0.4).pierce(Flight.ENDLESS).rehit(6).recklessly()))
            .delays(7, 0).changes(m -> m.addSpread(3.0)).desc("Cuts through soft ground and through you"));
    public static final SpellDef VAST_SAW_DISC = reg(SpellDef.bolt("vast_saw_disc", "Vast Saw Disc", 70,
            new BoltParams(0.35, 120, 16.0, 0.0, 0, "disc").bounce(10).eats(1.0, 1)
                    .flight(f -> f.size(0.9).pierce(Flight.ENDLESS).rehit(4).recklessly()))
            .delays(13, 0).changes(m -> m.addSpread(6.0)).desc("Slow, wide and hungry. Stand behind it"));
    public static final SpellDef SWELLING_ORB = reg(SpellDef.bolt("swelling_orb", "Swelling Orb", 70,
            new BoltParams(0.12, 60, 15.0, 0.0, 0, "swell").explode(0.8, true)
                    .flight(f -> f.pierce(Flight.ENDLESS).rehit(6).growth(0.03).knockback(0.3)))
            .delays(10, 0).desc("Slow. Grows until it fills a tunnel"));
    public static final SpellDef HEXED_ORB = reg(SpellDef.bolt("hexed_orb", "Hexed Orb", 40,
            new BoltParams(0.05, 40, 16.0, 0.0, 0, "hex").bounce(2).explode(0.5, true)
                    .flight(f -> f.accel(1.13).size(0.15).knockback(0.5))).delays(7, 0)
            .desc("Hangs in the air, then makes up its mind"));
    public static final SpellDef WHIRLING_ORB = reg(SpellDef.bolt("whirling_orb", "Whirling Orb", 50,
            new BoltParams(0.23, 34, 5.0, 0.0, 0, "whirl").area(Area.Kind.EMIT, 0.0, 2, 34.0)
                    .shards(2, new BoltParams(0.7, 12, 5.0, 0.0, 0, "whirl"))
                    .flight(f -> f.pierce(Flight.ENDLESS).rehit(5))).delays(7, 0).uses(15)
            .desc("Throws bolts out on both sides as it turns"));
    public static final SpellDef HELD_LIGHT = reg(SpellDef.bolt("held_light", "Held Light", 65,
            new BoltParams(1.7, 30, 5.0, 0.0, 0, "light").bounce(20).explode(2.3, true).hurtsCaster()
                    .flight(f -> f.accel(0.88).pierce(Flight.ENDLESS).rehit(8))).delays(13, 0)
            .changes(m -> m.addSpread(6.0)).desc("Slows to a stop, glows, and bursts"));
    public static final SpellDef DAWN_LANCE = reg(SpellDef.bolt("dawn_lance", "Dawn Lance", 120,
            new BoltParams(0.35, 90, 30.0, 0.0, 0, "hallowed").explode(2.6, true).hurtsCaster()
                    .flight(f -> f.accel(1.05).size(0.25).pierce(Flight.ENDLESS).knockback(0.5))).delays(10, 0)
            .changes(m -> m.addSpread(-10.0)).desc("Runs through a whole line, then bursts on the wall"));
    public static final SpellDef BURR_POD = reg(SpellDef.bolt("burr_pod", "Burr Pod", 20,
            new BoltParams(0.5, 40, 3.0, 0.02, 0, "seed").shards(8, new BoltParams(0.6, 14, 4.0, 0.02, 0, "seed")))
            .delays(13, 0).desc("Splits into eight prickly seeds"));
    public static final SpellDef BLAZING_BALL = reg(SpellDef.bolt("blazing_ball", "Blazing Ball", 70,
            new BoltParams(0.35, 40, 8.0, 0.0, 6, "star").explode(1.9, true).hurtsCaster()
                    .flight(f -> f.size(0.4).knockback(0.4))).delays(16, 0).uses(15)
            .desc("A slow ball of fire"));
    public static final SpellDef RIME_BALL = reg(SpellDef.bolt("rime_ball", "Rime Ball", 90,
            new BoltParams(0.35, 40, 8.0, 0.0, 0, "rime").explode(1.9, true).hurtsCaster()
                    .effect(BoltParams.Effect.FREEZE, 100.0).flight(f -> f.size(0.4).knockback(0.4))).delays(26, 0)
            .uses(15).desc("A slow ball of ice. What it reaches barely moves"));
    public static final SpellDef STORM_BALL = reg(SpellDef.bolt("storm_ball", "Storm Ball", 120,
            new BoltParams(0.25, 70, 25.0, 0.0, 0, "storm").explode(5.2, true).hurtsCaster()
                    .flight(f -> f.accel(1.02).size(0.4).knockback(1.0))).delays(40, 0).uses(3)
            .desc("A storm in a ball. Let it get far away"));
    public static final SpellDef THUNDER_STRIKE = reg(SpellDef.bolt("thunder_strike", "Thunder Strike", 70,
            new BoltParams(2.0, 13, 25.0, 0.0, 0, "storm").explode(2.4, false).hurtsCaster().flight(Flight::atOnce))
            .delays(16, 0).desc("Strikes in the same instant you cast it"));
    public static final SpellDef LOOSE_LIGHTNING = reg(SpellDef.bolt("loose_lightning", "Loose Lightning", 70,
            new BoltParams(1.6, 10, 6.0, 0.0, 0, "storm").explode(1.4, false).hurtsCaster().flight(f -> f.volley(3, 26)))
            .delays(16, 0).desc("Three crackling balls that go where they like"));
    public static final SpellDef LIGHT_RAY = reg(SpellDef.bolt("light_ray", "Light Ray", 30,
            new BoltParams(2.0, 12, 12.0, 0.0, 0, "ray").flight(f -> f.atOnce().knockback(0.4))).delays(-7, 0)
            .desc("Hits at once"));
    public static final SpellDef GREAT_LIGHT_RAY = reg(SpellDef.bolt("great_light_ray", "Great Light Ray", 110,
            new BoltParams(2.0, 15, 40.0, 0.0, 0, "great_ray")
                    .flight(f -> f.atOnce().size(0.5).pierce(Flight.ENDLESS).knockback(0.8))).delays(30, 0)
            .desc("A beam as wide as a door, through everyone in it"));
    public static final SpellDef LIGHT_CHISEL = reg(SpellDef.bolt("light_chisel", "Light Chisel", 10,
            new BoltParams(2.5, 2, 10.0, 0.0, 0, "ray").effect(BoltParams.Effect.DIG_HARD, 0.7).flight(Flight::atOnce))
            .delays(-12, -4).desc("Very short, very quick; cuts blocks and creatures, even cursed rock"));
    public static final SpellDef LIGHT_CHISEL_TIMER = reg(LIGHT_CHISEL.with(TriggerKind.TIMER, 1,
            "light_chisel_timer", "Light Chisel with Timer", 30));
    public static final SpellDef ROCK_BREAKER = reg(SpellDef.bolt("rock_breaker", "Rock Breaker", 0,
            new BoltParams(1.8, 1, 0.0, 0.0, 0, "dig").effect(BoltParams.Effect.DIG, 1.8)).delays(0, -4)
            .desc("Breaks a hole right in front of you, for nothing"));
    public static final SpellDef LEAPING_BOLT = reg(SpellDef.bolt("leaping_bolt", "Leaping Bolt", 80,
            new BoltParams(1.2, 24, 20.0, 0.0, 0, "leap").effect(BoltParams.Effect.LEAP, 9.0)
                    .flight(f -> f.pierce(6).homing(0.3))).delays(15, 0).changes(m -> m.addSpread(14.0))
            .desc("Leaps from one creature to the next"));
    public static final SpellDef GRAVE_MARK = reg(SpellDef.bolt("grave_mark", "Grave Mark", 80,
            new BoltParams(0.0, 23, 8.0, 0.0, 0, "grave").explode(2.7, true).hurtsCaster()
                    .flight(f -> f.size(1.0).pierce(Flight.ENDLESS).rehit(5))).delays(13, 0)
            .desc("Stands where you cast it, burns, then bursts. Step back"));
    public static final SpellDef GREAT_GRAVE_MARK = reg(SpellDef.bolt("great_grave_mark", "Great Grave Mark", 150,
            new BoltParams(0.0, 17, 10.0, 0.0, 0, "grave").explode(3.8, true).hurtsCaster()
                    .flight(f -> f.size(1.8).pierce(Flight.ENDLESS).rehit(3))).delays(23, 0).uses(8)
            .desc("A larger Grave Mark. Step back further"));
    public static final SpellDef RIME_GAZE = reg(SpellDef.bolt("rime_gaze", "Rime Gaze", 45,
            new BoltParams(0.75, 9, 2.0, 0.0, 0, "rime").effect(BoltParams.Effect.FREEZE, 80.0)
                    .flight(f -> f.volley(7, 34).pierce(Flight.ENDLESS))).delays(7, 0).uses(20)
            .desc("A cone of cold: slows whoever stands in it"));
    public static final SpellDef MENDING_BOLT = reg(SpellDef.bolt("mending_bolt", "Mending Bolt", 15,
            new BoltParams(1.3, 20, 0.0, 0.0, 0, "mend").effect(BoltParams.Effect.HEAL, 9.0)).delays(2, 0)
            .changes(m -> m.addSpread(2.0)).uses(20).alwaysLimited()
            .desc("Heals whoever it hits, friend or foe, but not you"));
    public static final SpellDef BITTER_MENDING = reg(SpellDef.bolt("bitter_mending", "Bitter Mending", 20,
            new BoltParams(1.3, 14, 30.0, 0.0, 0, "bitter").flight(f -> f.knockback(0.4))).delays(3, 0)
            .changes(m -> m.addSpread(3.0)).uses(20).alwaysLimited().desc("Looks like a Mending Bolt. It isn't"));
    public static final SpellDef GRAPPLE_BOLT = reg(SpellDef.bolt("grapple_bolt", "Grapple Bolt", 30,
            new BoltParams(1.4, 20, 7.0, 0.0, 0, "grapple").effect(BoltParams.Effect.GRAPPLE, 1.5)).delays(4, 0)
            .desc("Pulls you to where it lands"));
    public static final SpellDef TRADING_BOLT = reg(SpellDef.bolt("trading_bolt", "Trading Bolt", 5,
            new BoltParams(1.6, 14, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.SWAP, 0.0)).delays(1, 0)
            .desc("You and what it hits change places"));
    public static final SpellDef SHORT_HOP = reg(SpellDef.bolt("short_hop", "Short Hop", 20,
            new BoltParams(2.7, 3, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.TELEPORT, 0.0)
                    .flight(Flight::atOnce)).desc("Teleports you a few steps ahead, at once"));
    public static final SpellDef WAY_BACK = reg(SpellDef.bolt("way_back", "Way Back", 40,
            new BoltParams(0.0, 80, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.TELEPORT, 0.0)
                    .flight(Flight::ghostly)).delays(1, 0).desc("Brings you back here after a few seconds"));
    public static final SpellDef FETCHING_BOLT = reg(SpellDef.bolt("fetching_bolt", "Fetching Bolt", 20,
            new BoltParams(1.6, 14, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.FETCH, 0.0))
            .desc("Brings what it hits to you"));

    // ---- Fourth batch: fields that stay where they are cast, blasts, and casting from elsewhere ----
    public static final SpellDef RIME_FIELD = reg(SpellDef.bolt("rime_field", "Rime Field", 50,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "rime").area(Area.Kind.FREEZE, 3.2, 5, 30.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(15).desc("Foes inside it barely move"));
    public static final SpellDef MENDING_FIELD = reg(SpellDef.bolt("mending_field", "Mending Field", 80,
            new BoltParams(0.0, 88, 0.0, 0.0, 0, "mend").area(Area.Kind.HEAL, 3.2, 4, 2.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(2).alwaysLimited().desc("Heals everyone inside it, foes too"));
    public static final SpellDef STORM_FIELD = reg(SpellDef.bolt("storm_field", "Storm Field", 60,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "leap").area(Area.Kind.SHOCK, 3.2, 8, 6.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(15).desc("Shocks everyone inside it. Get out first"));
    public static final SpellDef LIFTING_FIELD = reg(SpellDef.bolt("lifting_field", "Lifting Field", 10,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "lift").area(Area.Kind.LIFT, 3.2, 1, 0.13).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(15).desc("Carries everyone inside it upward"));
    public static final SpellDef STRAY_FIELD = reg(SpellDef.bolt("stray_field", "Stray Field", 30,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "teleport").area(Area.Kind.WARP, 3.2, 10, 16.0)
                    .flight(Flight::ghostly)).as(SpellKind.AREA).delays(5, 0).uses(15)
            .desc("Whoever steps in is somewhere else, nobody knows where"));
    public static final SpellDef GATHERING = reg(SpellDef.bolt("gathering", "Gathering", 50,
            new BoltParams(0.0, 7, 0.0, 0.0, 0, "void").area(Area.Kind.GATHER, 7.0, 1, 0.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(3, 0).uses(20).desc("Everything nearby is suddenly here, bolts too"));
    public static final SpellDef VIOLET_BARRAGE = reg(SpellDef.bolt("violet_barrage", "Violet Barrage", 90,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "glimmer").area(Area.Kind.BLASTS, 6.0, 8, 0.0)
                    .shards(1, new BoltParams(0.0, 1, 0.0, 0.0, 0, "glimmer").explode(1.4, true).hurtsCaster())
                    .flight(Flight::ghostly)).as(SpellKind.AREA).delays(3, 0).uses(20)
            .desc("Small blasts all around for ten seconds"));
    public static final SpellDef THUNDERHEAD = reg(SpellDef.bolt("thunderhead", "Thunderhead", 90,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "cloud").area(Area.Kind.RAIN, 3.5, 7, 5.0)
                    .shards(1, new BoltParams(2.0, 10, 14.0, 0.0, 0, "storm").flight(Flight::atOnce))
                    .flight(Flight::ghostly)).as(SpellKind.AREA).delays(10, 0).uses(5)
            .desc("A cloud that strikes whatever is under it"));
    public static final SpellDef FALLING_SKY = reg(SpellDef.bolt("falling_sky", "Falling Sky", 225,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "star").area(Area.Kind.RAIN, 13.0, 6, 18.0)
                    .shards(1, new BoltParams(1.6, 40, 20.0, 0.01, 6, "star").explode(2.2, true).hurtsCaster()
                            .flight(f -> f.size(0.3))).flight(Flight::ghostly)).as(SpellKind.AREA).delays(33, 20).uses(2)
            .alwaysLimited().desc("Burning rock rains down for ten seconds. Find a roof"));
    public static final SpellDef PLAIN_BURST = reg(SpellDef.bolt("plain_burst", "Plain Burst", 80,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "bomb").explode(2.2, true).hurtsCaster()).as(SpellKind.AREA)
            .delays(1, 0).desc("Explodes right where it's cast. Best cast by something else"));
    public static final SpellDef PALE_BURST = reg(SpellDef.bolt("pale_burst", "Pale Burst", 80,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "hallowed").explode(2.7, true).hurtsCaster()).as(SpellKind.AREA)
            .delays(1, 0).desc("A wider, brighter Plain Burst"));
    public static final SpellDef FLAME_BURST = reg(SpellDef.bolt("flame_burst", "Flame Burst", 10,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(1.0, true).hurtsCaster()
                    .shards(8, new BoltParams(0.7, 6, 4.0, 0.01, 4, "flame"))).as(SpellKind.AREA).delays(1, 0)
            .desc("A cheap ring of fire"));
    public static final SpellDef THUNDER_BURST = reg(SpellDef.bolt("thunder_burst", "Thunder Burst", 110,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "storm").explode(2.6, true).hurtsCaster()
                    .shards(6, new BoltParams(1.2, 5, 12.0, 0.0, 0, "storm"))).as(SpellKind.AREA).delays(5, 0)
            .desc("A blast that throws lightning"));
    public static final SpellDef LOOSE_EARTH = reg(SpellDef.bolt("loose_earth", "Loose Earth", 240,
            new BoltParams(0.4, 30, 0.0, 0.0, 0, "dig").effect(BoltParams.Effect.CRUMBLE, 4.0)).uses(3)
            .desc("The ground it touches comes down"));
    public static final SpellDef FAR_CAST = reg(SpellDef.triggerBolt("far_cast", "Far Cast", 0,
            new BoltParams(2.6, 5, 0.0, 0.0, 0, "splinter").flight(f -> f.atOnce().pierce(Flight.ENDLESS)))
            .with(TriggerKind.EXPIRE, 1, "far_cast", "Far Cast", 0).as(SpellKind.UTILITY).delays(-2, 0)
            .desc("As if you stood 13 blocks further on"));
    public static final SpellDef FARTHER_CAST = reg(FAR_CAST.with(TriggerKind.EXPIRE, 1, "farther_cast",
            "Farther Cast", 20).lasting(10).delays(3, 0).changes(m -> m.addSpread(-6.0))
            .desc("As if you stood 26 blocks further on"));
    public static final SpellDef FOE_CAST = reg(SpellDef.triggerBolt("foe_cast", "Foe Cast", 100,
            new BoltParams(0.1, 1, 0.0, 0.0, 0, "teleport").effect(BoltParams.Effect.SEEK, 11.0).flight(Flight::ghostly))
            .with(TriggerKind.EXPIRE, 1, "foe_cast", "Foe Cast", 100).as(SpellKind.UTILITY).delays(7, 0)
            .changes(m -> m.addSpread(24.0)).desc("Right at one of the foes near you"));
    public static final SpellDef PATIENT_CAST = reg(SpellDef.triggerBolt("patient_cast", "Patient Cast", 20,
            new BoltParams(0.0, 34, 0.0, 0.0, 0, "hex").flight(Flight::ghostly))
            .with(TriggerKind.EXPIRE, 3, "patient_cast", "Patient Cast", 20).as(SpellKind.AREA).delays(3, 0)
            .desc("Waits here a moment and a half first"));

    // ---- Fifth batch: what was left of the earlier groups, and crates ----
    public static final SpellDef FESTIVAL_COMET = reg(SpellDef.bolt("festival_comet", "Festival Comet", 70,
            new BoltParams(0.3, 40, 20.0, 0.0, 0, "comet").explode(1.8, true).hurtsCaster().flight(f -> f.accel(1.06))
                    .shards(14, new BoltParams(0.7, 18, 5.0, 0.02, 2, "glimmer").flight(f -> f.accel(0.93)))).delays(18, 0)
            .uses(25).desc("Ends in a shower of light"));
    public static final SpellDef GREAT_HUNGRY_VOID = reg(SpellDef.bolt("great_hungry_void", "Great Hungry Void", 240,
            new BoltParams(0.0, 166, 0.0, 0.0, 0, "void").area(Area.Kind.PULL, 16.0, 2, 0.2).eats(2.4, 2)
                    .flight(Flight::ghostly)).as(SpellKind.AREA).delays(26, 0).uses(6)
            .desc("Stays where it's cast and lets nobody go"));
    public static final SpellDef GREAT_OVERFLOWING_STAR = reg(SpellDef.bolt("great_overflowing_star",
            "Great Overflowing Star", 240, new BoltParams(0.0, 166, 0.0, 0.0, 0, "overflow")
                    .area(Area.Kind.PUSH, 16.0, 2, 0.2).eats(2.4, 2).flight(Flight::ghostly)).as(SpellKind.AREA)
            .delays(26, 0).uses(6).desc("Stays where it's cast and lets nobody near"));
    public static final SpellDef SKITTERING_SWARM = reg(SpellDef.bolt("skittering_swarm", "Skittering Swarm", 40,
            new BoltParams(0.8, 90, 2.0, 0.0, 0, "seed").bounce(20).flight(f -> f.volley(8, 60).accel(0.995).knockback(0.1)))
            .delays(-1, 0).changes(m -> m.addSpread(20.0)).desc("Small biting things that bounce about for a while"));
    public static final SpellDef LASHING_VINE = reg(SpellDef.bolt("lashing_vine", "Lashing Vine", 20,
            new BoltParams(0.9, 5, 20.0, 0.0, 0, "mend").flight(f -> f.size(0.4).pierce(Flight.ENDLESS).knockback(1.0)))
            .delays(13, 0).desc("Short, wide and strong"));
    public static final SpellDef BURROWER = reg(SpellDef.bolt("burrower", "Burrower", 150,
            new BoltParams(0.6, 50, 10.0, 0.0, 0, "disc").bounce(10).explode(2.6, true).eats(1.2, 1)
                    .flight(f -> f.size(0.5).pierce(Flight.ENDLESS).rehit(5).homing(0.5))).delays(26, 13)
            .changes(m -> m.addSpread(20.0)).uses(10).alwaysLimited().desc("Digs its own way to the nearest foe"));
    public static final SpellDef BEAM_LANTERN = reg(SpellDef.bolt("beam_lantern", "Beam Lantern", 60,
            new BoltParams(0.12, 34, 0.0, 0.0, 0, "great_ray").area(Area.Kind.EMIT, 0.0, 4, 0.0)
                    .shards(1, new BoltParams(2.0, 6, 7.0, 0.0, 0, "ray").flight(Flight::atOnce)).flight(Flight::ghostly))
            .delays(2, 0).desc("Floats off and shines a cutting ray ahead"));
    public static final SpellDef CROSS_LANTERN = reg(SpellDef.bolt("cross_lantern", "Cross Lantern", 80,
            new BoltParams(0.12, 34, 0.0, 0.0, 0, "great_ray").area(Area.Kind.EMIT, 0.0, 4, 0.0)
                    .shards(4, new BoltParams(2.0, 6, 7.0, 0.0, 0, "ray").flight(Flight::atOnce)).flight(Flight::ghostly))
            .delays(5, 0).desc("A Beam Lantern with four rays. One of them points at you, harmlessly"));
    public static final SpellDef CUTTING_LANTERN = reg(SpellDef.bolt("cutting_lantern", "Cutting Lantern", 40,
            new BoltParams(0.12, 20, 0.0, 0.0, 0, "great_ray").area(Area.Kind.EMIT, 0.0, 4, 0.0)
                    .shards(1, new BoltParams(1.5, 3, 5.0, 0.0, 0, "ray").effect(BoltParams.Effect.DIG, 0.8)
                            .flight(Flight::atOnce)).flight(Flight::ghostly)).delays(0, 3)
            .desc("Its short ray cuts through soft ground"));
    public static final SpellDef SEEKING_COMET = reg(SpellDef.bolt("seeking_comet", "Seeking Comet", 60,
            new BoltParams(0.5, 90, 20.0, 0.0, 0, "comet").explode(2.0, true).hurtsCaster()
                    .flight(f -> f.accel(1.02).homing(0.7).knockback(0.4))).delays(0, 10).changes(m -> m.addSpread(3.0))
            .uses(20).desc("A comet that picks its own target"));
    public static final SpellDef POWDER_CRATE = reg(SpellDef.bolt("powder_crate", "Powder Crate", 40,
            new BoltParams(0.35, 2400, 0.0, 0.05, 0, "crate").explode(3.4, true).hurtsCaster().flight(Flight::resting)
                    .area(Area.Kind.DORMANT, 0.0, 4, 0.0)).delays(10, 0).uses(15)
            .desc("Harmless until a blast reaches it"));
    public static final SpellDef GREAT_POWDER_CRATE = reg(SpellDef.bolt("great_powder_crate", "Great Powder Crate", 40,
            new BoltParams(0.3, 2400, 0.0, 0.05, 0, "crate").explode(4.8, true).hurtsCaster().flight(Flight::resting)
                    .area(Area.Kind.DORMANT, 0.0, 4, 0.0)).delays(10, 0).uses(15)
            .desc("Harmless until a blast reaches it. Then not at all"));
    public static final SpellDef FIRE_KEG = reg(SpellDef.bolt("fire_keg", "Fire Keg", 75,
            new BoltParams(0.35, 2400, 0.0, 0.05, 0, "crate").explode(4.4, true).hurtsCaster().flight(Flight::resting)
                    .area(Area.Kind.DORMANT, 0.0, 4, 0.0)
                    .shards(12, new BoltParams(0.8, 24, 6.0, 0.03, 6, "flame"))).delays(33, 0).uses(10)
            .desc("A crate that spits fire everywhere when it goes"));

    // ---- Sixth batch: barriers of light ----
    public static final SpellDef GLOWING_FLOOR = reg(SpellDef.bolt("glowing_floor", "Glowing Floor", 70,
            new BoltParams(0.0, 133, 0.0, 0.0, 0, "barrier").area(Area.Kind.FLOOR, 5.0, 2, 20.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(2, 0).desc("A level sheet of light that burns whoever crosses it"));
    public static final SpellDef GLOWING_WALL = reg(SpellDef.bolt("glowing_wall", "Glowing Wall", 70,
            new BoltParams(0.0, 133, 0.0, 0.0, 0, "barrier").area(Area.Kind.WALL, 5.0, 2, 20.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(2, 0).desc("An upright sheet of light that burns whoever crosses it"));
    public static final SpellDef GLOWING_CAGE = reg(SpellDef.bolt("glowing_cage", "Glowing Cage", 70,
            new BoltParams(0.0, 133, 0.0, 0.0, 0, "barrier").area(Area.Kind.CAGE, 4.4, 2, 20.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(7, 0).uses(20).desc("Six sheets of light around where it's cast"));

    // ---- Seventh batch: walls that pass, and summoned things ----
    public static final SpellDef PASSING_WALL = reg(SpellDef.bolt("passing_wall", "Passing Wall", 40,
            new BoltParams(2.0, 1, 0.0, 0.0, 0, "passing").effect(BoltParams.Effect.WALL, 0.0)).as(SpellKind.UTILITY)
            .delays(13, 0).uses(20).desc("A wall of solid light for five seconds"));
    public static final SpellDef PASSING_STEP = reg(SpellDef.bolt("passing_step", "Passing Step", 30,
            new BoltParams(2.0, 1, 0.0, 0.0, 0, "passing").effect(BoltParams.Effect.PLATFORM, 0.0)).as(SpellKind.UTILITY)
            .delays(13, 0).uses(20).desc("A platform of solid light for five seconds"));
    public static final SpellDef BURST_GEESE = reg(SpellDef.bolt("burst_geese", "Burst Geese", 100,
            new BoltParams(0.9, 100, 25.0, 0.03, 0, "goose").bounce(5).explode(2.2, true).hurtsCaster()
                    .flight(f -> f.volley(3, 25).size(0.2).knockback(0.4))).delays(20, 7).uses(20)
            .desc("Three geese in a very bad mood"));
    public static final SpellDef VOLATILE_ELK = reg(SpellDef.bolt("volatile_elk", "Volatile Elk", 120,
            new BoltParams(0.7, 2400, 0.0, 0.05, 0, "elk").explode(2.8, true).hurtsCaster()
                    .flight(f -> f.running(0.22)).area(Area.Kind.TRIP, 1.4, 2, 0.0)).delays(27, 0).uses(10)
            .desc("Runs about until it meets someone, and then it bursts"));
    public static final SpellDef RUNAWAY_CART = reg(SpellDef.bolt("runaway_cart", "Runaway Cart", 75,
            new BoltParams(0.6, 140, 0.0, 0.05, 0, "crate").explode(3.4, true).hurtsCaster()
                    .flight(f -> f.running(0.3))).delays(20, 0).uses(6)
            .desc("Rolls ahead for seven seconds. It's full of powder"));
    public static final SpellDef HOLLOW_SHELL = reg(SpellDef.triggerBolt("hollow_shell", "Hollow Shell", 30,
            new BoltParams(0.7, 100, 0.0, 0.05, 0, "shell"))
            .with(TriggerKind.EXPIRE, 1, "hollow_shell", "Hollow Shell", 30).delays(-4, 0)
            .desc("An egg with the next spell inside. It breaks where it lands"));
    public static final SpellDef STRANDED_FISH = reg(SpellDef.bolt("stranded_fish", "Stranded Fish", 90,
            new BoltParams(0.7, 1200, 0.0, 0.05, 0, "fish").flight(Flight::resting)).delays(27, 0).uses(20)
            .desc("It's a fish"));

    // ---- Eighth batch: materials (the materials mod's; without it these do little) ----
    public static final SpellDef SLUDGE_BALL = reg(SpellDef.bolt("sludge_ball", "Sludge Ball", 20,
            new BoltParams(0.6, 60, 6.0, 0.03, 0, "sludge").splash("blight_sludge", 0.6).flight(f -> f.size(0.2).knockback(0.4)))
            .delays(3, 0).changes(m -> m.addSpread(4.0)).desc("A lob of something you would rather not touch"));
    public static final SpellDef ACID_BALL = reg(SpellDef.bolt("acid_ball", "Acid Ball", 20,
            new BoltParams(0.6, 60, 6.0, 0.03, 0, "acid").splash("acid", 2.0).flight(f -> f.size(0.2)))
            .delays(3, 0).uses(20).desc("Eats through whatever it lands on"));
    public static final SpellDef FLAME_JET = reg(SpellDef.bolt("flame_jet", "Flame Jet", 20,
            new BoltParams(0.75, 14, 3.0, 0.01, 4, "flame").splash("flame", 2.0).flight(f -> f.size(0.2).knockback(0.1)))
            .changes(m -> m.addSpread(4.0)).uses(60).desc("Short, hot, and it lights what burns"));
    public static final SpellDef RAIN_CLOUD = reg(SpellDef.bolt("rain_cloud", "Rain Cloud", 30,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "water").matter("flowing_water", Matter.How.DRIP, 1.0, 1.2, 8).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(10).desc("A small cloud with a lot of rain in it"));
    public static final SpellDef OIL_CLOUD = reg(SpellDef.bolt("oil_cloud", "Oil Cloud", 20,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "oil").matter("oil", Matter.How.DRIP, 1.0, 1.2, 8).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(15).desc("Rains oil. Mind the candles"));
    public static final SpellDef BLOOD_CLOUD = reg(SpellDef.bolt("blood_cloud", "Blood Cloud", 60,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "blood").matter("blood", Matter.How.DRIP, 1.0, 1.2, 8).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(10, 0).uses(3).desc("Rains blood, for whoever needs it"));
    public static final SpellDef ACID_CLOUD = reg(SpellDef.bolt("acid_cloud", "Acid Cloud", 90,
            new BoltParams(0.0, 133, 0.0, 0.0, 0, "acid").matter("acid", Matter.How.DRIP, 1.0, 1.2, 8).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(8).desc("Rains acid. Don't stand under it"));
    public static final SpellDef BLIGHT_MIST = reg(SpellDef.bolt("blight_mist", "Blight Mist", 40,
            new BoltParams(0.0, 160, 0.0, 0.0, 0, "sludge").matter("blight_gas", Matter.How.MIST, 1.0, 2.5, 10).flight(Flight::ghostly))
            .delays(3, 0).desc("A haze that poisons whoever breathes it"));
    public static final SpellDef OOZE_MIST = reg(SpellDef.bolt("ooze_mist", "Ooze Mist", 40,
            new BoltParams(0.0, 160, 0.0, 0.0, 0, "ooze").matter("ooze", Matter.How.MIST, 1.0, 2.5, 10).flight(Flight::ghostly))
            .delays(3, 0).desc("Fine drops that make everyone slow and sticky"));
    public static final SpellDef BLOOD_MIST = reg(SpellDef.bolt("blood_mist", "Blood Mist", 40,
            new BoltParams(0.0, 160, 0.0, 0.0, 0, "blood").matter("blood", Matter.How.MIST, 1.0, 2.5, 10).flight(Flight::ghostly))
            .delays(3, 0).uses(10).desc("A red haze that settles on everything"));
    public static final SpellDef BLIGHT_BURST = reg(SpellDef.bolt("blight_burst", "Blight Burst", 30,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "sludge").explode(1.8, true).hurtsCaster().splash("blight_sludge", 4.0))
            .as(SpellKind.AREA).delays(1, 0).desc("A blast at your staff that leaves sludge"));
    public static final SpellDef CLOD_OF_EARTH = reg(SpellDef.bolt("clod_of_earth", "Clod of Earth", 5,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "earth").splash("loose_earth", 10.0)).as(SpellKind.MATERIAL)
            .desc("Some earth, right here"));
    public static final SpellDef WATER_DROPS = reg(SpellDef.bolt("water_drops", "Water Drops", 0,
            new BoltParams(0.8, 120, 0.0, 0.05, 0, "water").splash("flowing_water", 0.25))
            .as(SpellKind.MATERIAL).delays(-5, -3).desc("A little at a time, for as long as you like"));
    public static final SpellDef OIL_DROPS = reg(SpellDef.bolt("oil_drops", "Oil Drops", 0,
            new BoltParams(0.8, 120, 0.0, 0.05, 0, "oil").splash("oil", 0.25))
            .as(SpellKind.MATERIAL).delays(-5, -3).desc("A little at a time, for as long as you like"));
    public static final SpellDef BLOOD_DROPS = reg(SpellDef.bolt("blood_drops", "Blood Drops", 0,
            new BoltParams(0.8, 120, 0.0, 0.05, 0, "blood").splash("blood", 0.25))
            .as(SpellKind.MATERIAL).delays(-5, -3).uses(250).desc("A little at a time, for as long as you like"));
    public static final SpellDef ACID_DROPS = reg(SpellDef.bolt("acid_drops", "Acid Drops", 0,
            new BoltParams(0.8, 120, 0.0, 0.05, 0, "acid").splash("acid", 0.25))
            .as(SpellKind.MATERIAL).delays(-5, -3).desc("A little at a time. Point it away from yourself"));
    public static final SpellDef RING_OF_FIRE = reg(SpellDef.bolt("ring_of_fire", "Ring of Fire", 20,
            new BoltParams(0.0, 20, 0.0, 0.0, 0, "flame").matter("flame", Matter.How.SHELL, 5.0, 3.5, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(7, 0).uses(15).desc("All round you, a few steps away"));
    public static final SpellDef RING_OF_ACID = reg(SpellDef.bolt("ring_of_acid", "Ring of Acid", 40,
            new BoltParams(0.0, 20, 0.0, 0.0, 0, "acid").matter("acid", Matter.How.SHELL, 5.0, 3.5, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(7, 0).uses(4).desc("All round you, a few steps away"));
    public static final SpellDef RING_OF_OIL = reg(SpellDef.bolt("ring_of_oil", "Ring of Oil", 20,
            new BoltParams(0.0, 20, 0.0, 0.0, 0, "oil").matter("oil", Matter.How.SHELL, 5.0, 3.5, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(7, 0).uses(15).desc("All round you, a few steps away"));
    public static final SpellDef RING_OF_WATER = reg(SpellDef.bolt("ring_of_water", "Ring of Water", 20,
            new BoltParams(0.0, 20, 0.0, 0.0, 0, "water").matter("flowing_water", Matter.How.SHELL, 5.0, 3.5, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(7, 0).uses(15).desc("All round you, a few steps away"));
    public static final SpellDef TURN_TO_WATER = reg(SpellDef.bolt("turn_to_water", "Turn To Water", 280,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "water").matter("flowing_water", Matter.How.TURN, 0.0, 3.0, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).uses(5).desc("The ground around your staff becomes water"));
    public static final SpellDef TURN_TO_OIL = reg(SpellDef.bolt("turn_to_oil", "Turn To Oil", 260,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "oil").matter("oil", Matter.How.TURN, 0.0, 3.0, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).uses(5).desc("The ground around your staff becomes oil"));
    public static final SpellDef TURN_TO_BLOOD = reg(SpellDef.bolt("turn_to_blood", "Turn To Blood", 270,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "blood").matter("blood", Matter.How.TURN, 0.0, 3.0, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).uses(3).desc("The ground around your staff becomes blood"));
    public static final SpellDef TURN_TO_SMOKE = reg(SpellDef.bolt("turn_to_smoke", "Turn To Smoke", 230,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "smoke").matter("smoke", Matter.How.TURN, 0.0, 3.0, 1).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).uses(5).desc("The ground around your staff becomes smoke"));
    public static final SpellDef SEA_OF_LAVA = reg(SpellDef.bolt("sea_of_lava", "Sea of Lava", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "lava").matter("molten_rock", Matter.How.SEA, 0.5, 7.0, 2).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(5, 0).uses(3).desc("Molten rock wherever you look"));
    public static final SpellDef SEA_OF_OIL = reg(SpellDef.bolt("sea_of_oil", "Sea of Oil", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "oil").matter("oil", Matter.How.SEA, 0.5, 7.0, 2).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(5, 0).uses(3).desc("More oil than anyone needs"));
    public static final SpellDef SEA_OF_WATER = reg(SpellDef.bolt("sea_of_water", "Sea of Water", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "water").matter("flowing_water", Matter.How.SEA, 0.5, 7.0, 2).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(5, 0).uses(3).desc("A flood, to go"));
    public static final SpellDef SEA_OF_ACID = reg(SpellDef.bolt("sea_of_acid", "Sea of Acid", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "acid").matter("acid", Matter.How.SEA, 0.5, 7.0, 2).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(5, 0).uses(3).desc("A flood that eats the floor"));
    public static final SpellDef SEA_OF_FUMES = reg(SpellDef.bolt("sea_of_fumes", "Sea of Fumes", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "acid").matter("acid_fumes", Matter.How.SEA, 0.5, 7.0, 2).flight(Flight::ghostly))
            .as(SpellKind.MATERIAL).delays(5, 0).uses(3).desc("Fumes in every direction. They burn"));
    public static final SpellDef POWDER_VACUUM = reg(SpellDef.bolt("powder_vacuum", "Powder Vacuum", 40,
            new BoltParams(0.0, 100, 0.0, 0.0, 0, "vacuum").matter("powder", Matter.How.SUCK, 16.0, 6.0, 4).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(3, 0).uses(20).desc("Gathers every powder around it, then lets go"));
    public static final SpellDef LIQUID_VACUUM = reg(SpellDef.bolt("liquid_vacuum", "Liquid Vacuum", 40,
            new BoltParams(0.0, 100, 0.0, 0.0, 0, "vacuum").matter("liquid", Matter.How.SUCK, 16.0, 6.0, 4).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(3, 0).uses(20).desc("Gathers every liquid around it, then lets go"));

    // ---- Ninth batch: the giants ----
    public static final SpellDef LAST_DAWN = reg(SpellDef.bolt("last_dawn", "Last Dawn", 500,
            new BoltParams(1.2, 120, 100.0, 0.0, 10, "star").effect(BoltParams.Effect.HUGE_BLAST, 14.0)
                    .flight(f -> f.size(0.5).knockback(1.5))).delays(17, 267).uses(1).alwaysLimited()
            .desc("There won't be another"));
    public static final SpellDef HALLOWED_COLOSSUS = reg(SpellDef.bolt("hallowed_colossus", "Hallowed Colossus", 600,
            new BoltParams(0.45, 87, 0.0, 0.04, 0, "hallowed").effect(BoltParams.Effect.HUGE_BLAST, 12.0)
                    .flight(Flight::resting)).delays(40, 53).uses(2).alwaysLimited().desc("Run further"));
    public static final SpellDef ENDLESS_HUNGER = reg(SpellDef.bolt("endless_hunger", "Endless Hunger", 500,
            new BoltParams(0.2, 333, 8.0, 0.0, 0, "void").area(Area.Kind.PULL, 24.0, 2, 0.26).eats(4.0, 2)
                    .flight(f -> f.ghostly().accel(0.995))).as(SpellKind.AREA).delays(40, 33).uses(6).alwaysLimited()
            .desc("It was hungry before you cast it"));
    public static final SpellDef ENDLESS_OVERFLOW = reg(SpellDef.bolt("endless_overflow", "Endless Overflow", 500,
            new BoltParams(0.2, 333, 8.0, 0.0, 0, "overflow").area(Area.Kind.PUSH, 24.0, 2, 0.26).eats(4.0, 2)
                    .flight(f -> f.ghostly().accel(0.995))).as(SpellKind.AREA).delays(40, 33).uses(6).alwaysLimited()
            .desc("There is no standing near it"));
    public static final SpellDef GREAT_SILENCE = reg(SpellDef.bolt("great_silence", "Great Silence", 240,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "hex").effect(BoltParams.Effect.ERASE, 22.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(50, 80).uses(5).desc("Every foe around you is gone, and some of your health"));
    public static final SpellDef BOULDER = reg(SpellDef.bolt("boulder", "Boulder", 100,
            new BoltParams(0.3, 2400, 30.0, 0.06, 0, "rock").flight(f -> f.resting().size(0.4).pierce(Flight.ENDLESS)
                    .rehit(10).knockback(1.0))).uses(3).desc("Hurts whoever it falls on. It can be kicked"));

    // ---- Tenth batch: dark fire, and what stops or bends shots ----
    public static final SpellDef DARK_FLAME = reg(SpellDef.bolt("dark_flame", "Dark Flame", 85,
            new BoltParams(0.5, 33, 0.0, 0.0, 0, "dark").area(Area.Kind.TRAIL, 0.9, 1, 0.0)
                    .shards(1, new BoltParams(0.0, 30, 11.0, 0.0, 0, "dark").flight(f -> f.size(0.35)))).delays(7, 0).uses(60)
            .desc("Passes by, and what it leaves behind burns"));
    public static final SpellDef SHIELD_FIELD = reg(SpellDef.bolt("shield_field", "Shield Field", 20,
            new BoltParams(0.0, 2400, 0.0, 0.0, 0, "shield").area(Area.Kind.SHIELD, 3.2, 1, 480.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(10).desc("Shots stay out, until it has had enough"));
    public static final SpellDef CIRCLING_SHIELDS = reg(SpellDef.bolt("circling_shields", "Circling Shields", 40,
            new BoltParams(0.0, 167, 0.0, 0.0, 0, "shield").area(Area.Kind.RING, 1.8, 1, 4.0).flight(Flight::ghostly))
            .delays(7, 0).desc("Four small shields go round you"));
    public static final SpellDef GREAT_CIRCLING_SHIELDS = reg(SpellDef.bolt("great_circling_shields",
            "Great Circling Shields", 60, new BoltParams(0.0, 167, 0.0, 0.0, 0, "shield")
                    .area(Area.Kind.RING, 4.4, 1, 8.0).flight(Flight::ghostly)).delays(10, 0)
            .desc("Eight of them, further out"));
    public static final SpellDef SHOT_STORM_FIELD = reg(SpellDef.bolt("shot_storm_field", "Shot Storm Field", 140,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "storm").area(Area.Kind.STRIKE, 5.3, 1, 0.0)
                    .shards(1, THUNDER_STRIKE.bolt()).flight(Flight::ghostly)).as(SpellKind.AREA).delays(5, 0).uses(6)
            .desc("Any shot in it becomes lightning, going out"));
    public static final SpellDef SHOT_WELL = reg(SpellDef.bolt("shot_well", "Shot Well", 120,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "void").area(Area.Kind.BEND, 10.0, 1, 0.5).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(6).desc("Shots fall into it. People don't"));

    // ---- Eleventh batch: spirits, swarms and what comes out of things ----
    public static final SpellDef SPIRIT_MIST = reg(SpellDef.bolt("spirit_mist", "Spirit Mist", 40,
            new BoltParams(0.0, 160, 0.0, 0.0, 0, "spirits").matter("spirits", Matter.How.MIST, 1.0, 2.5, 10)
                    .flight(Flight::ghostly)).delays(3, 0).desc("Breathe in. Or better, don't"));
    public static final SpellDef SPIRIT_BURST = reg(SpellDef.bolt("spirit_burst", "Spirit Burst", 30,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "spirits").explode(2.2, true).hurtsCaster().splash("spirits", 4.0))
            .as(SpellKind.AREA).delays(1, 0).desc("A blast at your staff, and a round for everyone"));
    public static final SpellDef TURN_TO_SPIRITS = reg(SpellDef.bolt("turn_to_spirits", "Turn To Spirits", 240,
            new BoltParams(0.0, 2, 0.0, 0.0, 0, "spirits").matter("spirits", Matter.How.TURN, 0.0, 3.0, 1)
                    .flight(Flight::ghostly)).as(SpellKind.MATERIAL).uses(5)
            .desc("The ground around your staff becomes strong drink"));
    public static final SpellDef SEA_OF_SPIRITS = reg(SpellDef.bolt("sea_of_spirits", "Sea of Spirits", 140,
            new BoltParams(0.0, 18, 0.0, 0.0, 0, "spirits").matter("spirits", Matter.How.SEA, 0.5, 7.0, 2)
                    .flight(Flight::ghostly)).as(SpellKind.MATERIAL).delays(5, 0).uses(3)
            .desc("Keep it away from fire"));
    public static final SpellDef FLY_SWARM = reg(SpellDef.bolt("fly_swarm", "Fly Swarm", 60,
            new BoltParams(0.3, 250, 3.5, 0.0, 0, "fly").effect(BoltParams.Effect.SWARM, 0.0).bounce(1000)
                    .flight(f -> f.volley(4, 6).size(0.1).pierce(Flight.ENDLESS).rehit(7).knockback(0.1)))
            .as(SpellKind.AREA).delays(20, 7).desc("Four flies that never leave you. Others mind them more"));
    public static final SpellDef EMBER_SWARM = reg(SpellDef.bolt("ember_swarm", "Ember Swarm", 70,
            new BoltParams(0.3, 283, 3.75, 0.0, 2, "flame").effect(BoltParams.Effect.SWARM, 0.0).bounce(1000)
                    .flight(f -> f.volley(3, 12).size(0.1).pierce(Flight.ENDLESS).rehit(7).knockback(0.1)))
            .as(SpellKind.AREA).delays(20, 7).desc("Three burning bugs that never leave you"));
    public static final SpellDef WASP_SWARM = reg(SpellDef.bolt("wasp_swarm", "Wasp Swarm", 80,
            new BoltParams(0.3, 367, 7.0, 0.0, 0, "wasp").effect(BoltParams.Effect.SWARM, 0.0).bounce(1000)
                    .flight(f -> f.volley(5, 24).size(0.1).pierce(Flight.ENDLESS).rehit(7).knockback(0.1)))
            .as(SpellKind.AREA).delays(20, 7).desc("Five wasps that never leave you"));
    public static final SpellDef FAITHFUL_FLY = reg(SpellDef.bolt("faithful_fly", "Faithful Fly", 120,
            new BoltParams(0.3, 600, 10.0, 0.0, 0, "fly").effect(BoltParams.Effect.SWARM, 7.0).bounce(1000)
                    .flight(f -> f.volley(1, 24).size(0.1).pierce(Flight.ENDLESS).rehit(7).knockback(0.1)))
            .as(SpellKind.AREA).delays(27, 13).desc("One fly. It goes for whoever comes near you"));
    public static final SpellDef VINE_GATE = reg(SpellDef.bolt("vine_gate", "Vine Gate", 140,
            new BoltParams(0.0, 267, 0.0, 0.0, 0, "mend").area(Area.Kind.LASH, 8.0, 7, 0.0).shards(1, LASHING_VINE.bolt())
                    .flight(Flight::ghostly)).delays(10, 0).uses(5).desc("Something on the other side reaches through"));
    public static final SpellDef STRANGE_EGG = reg(SpellDef.bolt("strange_egg", "Strange Egg", 100,
            new BoltParams(0.6, 60, 0.0, 0.04, 0, "egg").effect(BoltParams.Effect.HATCH, 0.0).flight(f -> f.size(0.1)))
            .uses(2).desc("Whatever is in it will like you"));
    public static final SpellDef STONE_FRIEND = reg(SpellDef.bolt("stone_friend", "Stone Friend", 120,
            new BoltParams(1.28, 20, 0.0, 0.0, 0, "rock").effect(BoltParams.Effect.COBBLING, 0.0).flight(f -> f.size(0.15)))
            .as(SpellKind.SUMMON).delays(27, 0).uses(10).desc("A pebble with a mind of its own, and it likes you"));
    public static final SpellDef ARMED_WRAITH = reg(SpellDef.bolt("armed_wraith", "Armed Wraith", 300,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "passing").effect(BoltParams.Effect.WRAITH, 0.0).flight(Flight::ghostly))
            .as(SpellKind.UTILITY).uses(1).alwaysLimited().desc("A ghost that brings its own staff, and fights for you"));
    public static final SpellDef FURY_FIELD = reg(SpellDef.bolt("fury_field", "Fury Field", 30,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "grave").area(Area.Kind.RAGE, 3.2, 5, 240.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(15).desc("Everyone inside hits twice as hard, foes too"));
    public static final SpellDef WORMFALL = reg(SpellDef.bolt("wormfall", "Wormfall", 225,
            new BoltParams(0.0, 133, 0.0, 0.0, 0, "earth").area(Area.Kind.WORMS, 22.0, 13, 33.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(33, 20).uses(2).alwaysLimited()
            .desc("The ground is gone, and they are coming down. Run"));
    public static final SpellDef FLEECE_FIELD = reg(SpellDef.bolt("fleece_field", "Fleece Field", 50,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "hex").area(Area.Kind.SHEEP, 3.2, 5, 200.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(5).desc("Foes that step in are sheep for a while"));
    public static final SpellDef SHIFTING_FIELD = reg(SpellDef.bolt("shifting_field", "Shifting Field", 20,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "hex").area(Area.Kind.CHANGE, 3.2, 5, 200.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(10).desc("Foes that step in are something else for a while. Anything"));
    public static final SpellDef GREAT_FLOCK = reg(SpellDef.bolt("great_flock", "Great Flock", 220,
            new BoltParams(0.0, 1, 0.0, 0.0, 0, "hex").effect(BoltParams.Effect.SHEEP, 22.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(47, 80).uses(3).desc("Everyone around is a sheep. Everyone"));
    public static final SpellDef MENAGERIE = reg(SpellDef.bolt("menagerie", "Menagerie", 120,
            new BoltParams(0.0, 200, 0.0, 0.0, 0, "passing").area(Area.Kind.ANIMALS, 5.3, 1, 0.0).flight(Flight::ghostly))
            .as(SpellKind.AREA).delays(5, 0).uses(6).desc("Any shot in it becomes something that bleats or quacks"));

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

    public static final SpellDef HEAVY_SPREAD = reg(SpellDef.modifier("heavy_spread", "Wild Aim", 2,
            m -> m.addSpread(300.0)).delays(-3, -6).desc("Casts and recharges faster, but flies off anywhere"));
    public static final SpellDef QUICK_RECHARGE = reg(SpellDef.modifier("quick_recharge", "Quick Recharge", 12,
            m -> m).delays(-3, -8).desc("Shorter cast delay and recharge"));
    public static final SpellDef LONG_LIFE = reg(SpellDef.modifier("long_life", "Lasting Magic", 35,
            m -> m.addLifetime(30)).delays(4, 0).desc("Projectiles last 1.5 s longer"));
    public static final SpellDef SHORT_LIFE = reg(SpellDef.modifier("short_life", "Brief Magic", 8,
            m -> m.addLifetime(-14)).delays(-5, 0).desc("Projectiles end 0.7 s sooner; casts faster"));
    public static final SpellDef INSTANT_END = reg(SpellDef.modifier("instant_end", "Blink of Magic", 1,
            m -> m.addLifetime(-67)).delays(-5, 0).desc("Projectiles end 3.3 s sooner; casts faster"));
    public static final SpellDef GRAVITY = reg(SpellDef.modifier("gravity", "Weighted Shot", 1,
            m -> m.addGravity(0.06)).desc("Projectiles fall"));
    public static final SpellDef ANTI_GRAVITY = reg(SpellDef.modifier("anti_gravity", "Rising Shot", 1,
            m -> m.addGravity(-0.06)).desc("Projectiles float upward"));
    public static final SpellDef SLOWING_SHOT = reg(SpellDef.modifier("slowing_shot", "Slowing Shot", 10,
            m -> m.scaleSpeed(1.7).scaleAccel(0.86)).delays(-3, 0).desc("Starts fast and keeps slowing down"));
    public static final SpellDef LIGHT_SHOT = reg(SpellDef.modifier("light_shot", "Feather Shot", 5,
            m -> m.addDamage(-2.0).shrinkAddedBlast(0.8).scaleSpeed(3.0).addSpread(-6.0)).delays(-1, 0)
            .desc("Much faster and straighter, but weaker"));
    public static final SpellDef KNOCKBACK = reg(SpellDef.modifier("knockback", "Shoving Shot", 5,
            m -> m.addKnockback(1.2)).desc("Hits push much harder"));
    public static final SpellDef RECOIL = reg(SpellDef.modifier("recoil", "Kickback", 5,
            m -> m.addRecoil(0.7)).desc("Casting throws you backward"));
    public static final SpellDef NO_RECOIL = reg(SpellDef.modifier("no_recoil", "Firm Footing", 5,
            m -> m.addRecoil(-1.0)).desc("Takes the kick out of casting"));
    public static final SpellDef BLOODTHIRST = reg(SpellDef.modifier("bloodthirst", "Bloodthirst", 2,
            m -> m.addDamage(7.0).addSpread(6.0).withSelfHits()).delays(3, 0)
            .desc("+7 damage, but it can hit you too"));
    public static final SpellDef HARMLESS_SHOT = reg(SpellDef.modifier("harmless_shot", "Hollow Shot", 5,
            m -> m.withoutDamage().addLifetime(90)).delays(-2, 0)
            .desc("Projectiles last much longer but do no damage"));
    public static final SpellDef NO_BOUNCE = reg(SpellDef.modifier("no_bounce", "Dead Stop", 0,
            Mods::withoutBounces).desc("Projectiles no longer bounce"));
    public static final SpellDef NO_BLAST = reg(SpellDef.modifier("no_blast", "Muffle", 0,
            m -> m.scaleBlast(0.0)).delays(-5, 0).desc("Projectiles no longer explode; casts faster"));
    public static final SpellDef DENSE_BLAST = reg(SpellDef.modifier("dense_blast", "Packed Blast", 40,
            m -> m.scaleBlast(0.4).scaleBlastDamage(2.0)).delays(5, 0)
            .desc("Explosions are much smaller and twice as strong"));

    public static final SpellDef ADD_EXPIRE_TRIGGER = reg(SpellDef.addTrigger("add_expire_trigger", "Add Last Word", 20,
            TriggerKind.EXPIRE).desc("The next projectile is free and casts the spell after it wherever it ends"));

    // Paths: how projectiles fly (Path, cast/BoltPath).
    public static final SpellDef PATH_WEAVE = reg(SpellDef.modifier("path_weave", "Serpent's Path", 0,
            m -> m.addPath(Path.WEAVE).scaleSpeed(2.0))
            .desc("Projectiles swing from side to side, twice as fast"));
    public static final SpellDef PATH_JITTER = reg(SpellDef.modifier("path_jitter", "Drunken Path", 0,
            m -> m.addPath(Path.JITTER).scaleSpeed(2.0))
            .desc("Projectiles swerve at random, twice as fast"));
    public static final SpellDef PATH_PING_PONG = reg(SpellDef.modifier("path_ping_pong", "There and Back", 0,
            m -> m.addPath(Path.PING_PONG).addLifetime(9))
            .desc("Projectiles fly back and forth and last longer"));
    public static final SpellDef PATH_AVOID = reg(SpellDef.modifier("path_avoid", "Wall-Shy Path", 0,
            m -> m.addPath(Path.AVOID_WALLS)).delays(4, 0)
            .desc("Projectiles steer away from blocks"));
    public static final SpellDef PATH_HOVER = reg(SpellDef.modifier("path_hover", "Skimming Path", 0,
            m -> m.addPath(Path.HOVER)).delays(4, 0)
            .desc("Projectiles keep just above the ground"));
    public static final SpellDef PATH_DROP = reg(SpellDef.modifier("path_drop", "Plunge", 0,
            m -> m.addPath(Path.DROP).scaleSpeed(1.2)).delays(-3, 0)
            .desc("Projectiles turn straight down after a moment, twice as fast"));
    public static final SpellDef PATH_CLIMB = reg(SpellDef.modifier("path_climb", "Soar", 0,
            m -> m.addPath(Path.CLIMB).scaleSpeed(1.2)).delays(-3, 0)
            .desc("Projectiles turn straight up after a moment, twice as fast"));
    public static final SpellDef PATH_LEVEL = reg(SpellDef.modifier("path_level", "Level Flight", 0,
            m -> m.addPath(Path.LEVEL).addDamage(1.0)).delays(-2, 0)
            .desc("Projectiles never climb or fall; a little more damage"));
    public static final SpellDef PATH_EIGHTHS = reg(SpellDef.modifier("path_eighths", "Compass Path", 0,
            m -> m.addPath(Path.EIGHTHS).addDamage(0.7)).delays(-1, 0)
            .desc("Projectiles fly only straight or diagonally; a little more damage"));
    public static final SpellDef PATH_CIRCLE = reg(SpellDef.modifier("path_circle", "Roundabout", 0,
            m -> m.addPath(Path.CIRCLE).addDamage(0.5).addLifetime(9)).delays(-2, 0)
            .desc("Projectiles fly in circles and last longer"));
    public static final SpellDef PATH_SPIRAL = reg(SpellDef.modifier("path_spiral", "Unwinding Path", 0,
            m -> m.addPath(Path.SPIRAL).addDamage(0.5).addLifetime(17)).delays(-2, 0)
            .desc("Projectiles spiral outward and last longer"));
    public static final SpellDef PATH_BLINK = reg(SpellDef.modifier("path_blink", "Stutter Step", 2,
            m -> m.addPath(Path.BLINK).scaleSpeed(0.33).addLifetime(27)).delays(-4, 0)
            .desc("Slow projectiles that skip ahead, through thin walls too"));
    public static final SpellDef PATH_ORBIT = reg(SpellDef.modifier("path_orbit", "Satellite", 2,
            m -> m.addPath(Path.ORBIT).addDamage(0.5).addLifetime(27)).delays(-7, 0)
            .desc("Projectiles circle you, through blocks, and last longer"));
    // Other kinds of homing.
    public static final SpellDef HOMING_CLOSE = reg(SpellDef.modifier("homing_close", "Bloodhound", 30,
            m -> m.addPath(Path.SEEK_CLOSE))
            .desc("Projectiles turn sharply toward foes close by"));
    public static final SpellDef HOMING_PULL = reg(SpellDef.modifier("homing_pull", "Lodestone", 60,
            m -> m.addPath(Path.PULLED))
            .desc("Foes draw projectiles in, even from behind; slow ones speed up"));
    public static final SpellDef HOMING_HARDER = reg(SpellDef.modifier("homing_harder", "Growing Hunger", 45,
            m -> m.addPath(Path.SEEK_HARDER))
            .desc("Projectiles seek foes, slowly at first, then ever faster"));
    public static final SpellDef HOMING_AIM = reg(SpellDef.modifier("homing_aim", "Keen Eye", 20,
            m -> m.addPath(Path.AIM_AT_FOE))
            .desc("Projectiles leave toward the nearest foe in sight"));
    public static final SpellDef HOMING_CURSOR = reg(SpellDef.modifier("homing_cursor", "Mind's Eye", 25,
            m -> m.addPath(Path.FOLLOW_AIM))
            .desc("Projectiles keep turning to where you aim"));
    public static final SpellDef HOMING_FLEE = reg(SpellDef.modifier("homing_flee", "Cold Shoulder", 1,
            m -> m.addPath(Path.FLEE_FOES)).delays(-7, 0)
            .desc("Projectiles turn away from foes; casts much faster"));
    public static final SpellDef HOMING_CASTER = reg(SpellDef.modifier("homing_caster", "Homecoming", 10,
            m -> m.addReturning(0.1)).desc("Projectiles turn round and come back to you"));

    // What a projectile does besides flying and hitting (Extra).
    public static final SpellDef BOUNCE_BLAST = reg(SpellDef.modifier("bounce_blast", "Angry Bounce", 20,
            m -> m.addExtra(Extra.BOUNCE_BLAST).addBounces(1).addRecoil(0.08)).delays(8, 0)
            .desc("Explodes at each bounce; bounces once more"));
    public static final SpellDef BOUNCE_POP = reg(SpellDef.modifier("bounce_pop", "Crackling Bounce", 10,
            m -> m.addExtra(Extra.BOUNCE_POP).addBounces(1).addRecoil(0.04)).delays(3, 0)
            .desc("A small blast at each bounce; bounces once more"));
    public static final SpellDef BOUNCE_BUBBLES = reg(SpellDef.modifier("bounce_bubbles", "Frothy Bounce", 20,
            m -> m.addExtra(Extra.BOUNCE_BUBBLES).addBounces(1)).delays(3, 0)
            .desc("Bubbles fly off at each bounce; bounces once more"));
    public static final SpellDef BOUNCE_COPIES = reg(SpellDef.modifier("bounce_copies", "Breeding Bounce", 80,
            m -> m.addExtra(Extra.BOUNCE_COPIES).addBounces(1).addRecoil(0.04)).delays(11, 0)
            .desc("Four copies fly off at each bounce; bounces once more"));
    public static final SpellDef BOUNCE_ZAP = reg(SpellDef.modifier("bounce_zap", "Charged Bounce", 40,
            m -> m.addExtra(Extra.BOUNCE_ZAP).addBounces(1).addRecoil(0.04)).delays(8, 0)
            .desc("Sparks fly off at each bounce; bounces once more"));
    public static final SpellDef THROW_FIRE = reg(SpellDef.modifier("throw_fire", "Fire Flinger", 110,
            m -> m.addExtra(Extra.THROW_FIRE)).uses(16)
            .desc("Flings fire in all directions as it flies"));
    public static final SpellDef THROW_ZAPS = reg(SpellDef.modifier("throw_zaps", "Spark Flinger", 110,
            m -> m.addExtra(Extra.THROW_ZAPS)).uses(16)
            .desc("Flings sparks in all directions as it flies"));
    public static final SpellDef THROW_FIRE_SIDEWAYS = reg(SpellDef.modifier("throw_fire_sideways", "Fire on Both Sides", 130,
            m -> m.addExtra(Extra.THROW_FIRE_SIDEWAYS)).uses(20)
            .desc("Flings fire to both sides as it flies"));
    public static final SpellDef COPIES_ANYWHERE = reg(SpellDef.modifier("copies_anywhere", "Wild Offspring", 100,
            m -> m.addExtra(Extra.COPIES_ANYWHERE)).delays(5, 0)
            .desc("Sheds copies in all directions as it flies"));
    public static final SpellDef COPIES_DOWN = reg(SpellDef.modifier("copies_down", "Falling Offspring", 120,
            m -> m.addExtra(Extra.COPIES_DOWN)).delays(5, 0)
            .desc("Drops copies as it flies"));
    public static final SpellDef COPIES_UP = reg(SpellDef.modifier("copies_up", "Rising Offspring", 120,
            m -> m.addExtra(Extra.COPIES_UP)).delays(5, 0)
            .desc("Sends copies upward as it flies"));
    public static final SpellDef COPIES_BEHIND = reg(SpellDef.modifier("copies_behind", "Lingering Wake", 150,
            m -> m.addExtra(Extra.COPIES_BEHIND)).delays(7, 0)
            .desc("Leaves copies hanging along its path"));
    public static final SpellDef COPIES_AT_END = reg(SpellDef.modifier("copies_at_end", "Last Brood", 90,
            m -> m.addExtra(Extra.COPIES_AT_END)).delays(5, 0).uses(30)
            .desc("Bursts into 8 copies where it ends"));
    public static final SpellDef RAIN = reg(SpellDef.modifier("rain", "Rainmaker", 90,
            m -> m.addExtra(Extra.RAIN)).delays(8, 0)
            .desc("Breaks into 5 exploding darts straight down once it falls"));
    public static final SpellDef STAR = reg(SpellDef.modifier("star", "Starburst", 100,
            m -> m.addExtra(Extra.STAR)).delays(7, 0)
            .desc("Breaks into 8 exploding darts once it is slow"));
    public static final SpellDef BOMBLETS = reg(SpellDef.modifier("bomblets", "Clutch of Bombs", 30,
            m -> m.addExtra(Extra.BOMBLETS).addExplosion(0.5).addRecoil(0.04)).delays(7, 0)
            .desc("Drops 8 little bombs where it ends; a wider blast"));
    public static final SpellDef CHAIN = reg(SpellDef.modifier("chain", "And On It Goes", 70,
            m -> m.addExtra(Extra.CHAIN).addLifetime(-10).addDamage(-2.0).shrinkAddedBlast(0.7).addSpread(10.0))
            .desc("Cast again where it ends, 4 times; weaker and shorter"));
    public static final SpellDef SPLIT_OFF = reg(SpellDef.modifier("split_off", "Flanked", 10,
            m -> m.addExtra(Extra.SPLIT_OFF)).delays(2, 0)
            .desc("A slower copy flies to either side"));
    public static final SpellDef STING = reg(SpellDef.modifier("sting", "Stinging Air", 30,
            m -> m.addExtra(Extra.STING))
            .desc("Hurts everything within 2 blocks of it"));
    public static final SpellDef DEVOUR = reg(SpellDef.modifier("devour", "Devour Magic", 110,
            m -> m.addExtra(Extra.DEVOUR)).delays(13, 0)
            .desc("Takes in your other projectiles near you, and their damage"));
    public static final SpellDef THROUGH_BLOCKS = reg(SpellDef.modifier("through_blocks", "Wall Walker", 160,
            Mods::withThroughBlocks).delays(17, 13)
            .desc("Passes through blocks, slowed down by them"));
    public static final SpellDef CHILL = reg(SpellDef.modifier("chill", "Cold Touch", 10, m -> m.addChill(60))
            .desc("Slows and chills what it hits for 3 seconds"));
    public static final SpellDef BOUNCE_PULL = reg(SpellDef.modifier("bounce_pull", "Hungry Bounce", 60,
            m -> m.addExtra(Extra.BOUNCE_PULL).addBounces(1).addRecoil(0.04)).delays(13, 0).uses(20)
            .desc("Pulls everything near toward each bounce; bounces once more"));
    public static final SpellDef ORBIT_DISCS = reg(SpellDef.modifier("orbit_discs", "Saw Ring", 70,
            m -> m.addExtra(Extra.ORBIT_DISCS))
            .desc("Four discs circle it as it flies"));
    public static final SpellDef ORBIT_FIRE = reg(SpellDef.modifier("orbit_fire", "Ember Ring", 40,
            m -> m.addExtra(Extra.ORBIT_FIRE))
            .desc("Four fireballs circle it as it flies"));
    public static final SpellDef ORBIT_BOMBS = reg(SpellDef.modifier("orbit_bombs", "Ring of Ruin", 250,
            m -> m.addExtra(Extra.ORBIT_BOMBS)).uses(3)
            .desc("Four big bombs circle it as it flies"));
    public static final SpellDef ORBIT_COPIES = reg(SpellDef.modifier("orbit_copies", "Satellites", 90,
            m -> m.addExtra(Extra.ORBIT_COPIES))
            .desc("Four copies circle it as it flies"));
    public static final SpellDef CLING_FIRE = reg(SpellDef.modifier("cling_fire", "Clinging Fire", 90,
            m -> m.addExtra(Extra.CLING_FIRE)).uses(20)
            .desc("What it hits flings fire at everyone else for 10 seconds"));
    public static final SpellDef CLING_ZAPS = reg(SpellDef.modifier("cling_zaps", "Clinging Sparks", 90,
            m -> m.addExtra(Extra.CLING_ZAPS)).uses(20)
            .desc("What it hits flings sparks at everyone else for 10 seconds"));
    public static final SpellDef CLING_PULL = reg(SpellDef.modifier("cling_pull", "Clinging Pull", 110,
            m -> m.addExtra(Extra.CLING_PULL)).uses(20)
            .desc("What it hits pulls everything toward it for 10 seconds"));
    public static final SpellDef SEND_AWAY = reg(SpellDef.modifier("send_away", "Begone", 10,
            m -> m.addExtra(Extra.SEND_AWAY)).uses(50)
            .desc("What it hits is suddenly somewhere else nearby"));
    public static final SpellDef JUMP = reg(SpellDef.modifier("jump", "Sudden Arrival", 60,
            m -> m.addExtra(Extra.JUMP).scaleSpeed(0.75).addSpread(6.0)).delays(3, 0)
            .desc("Is suddenly at any foe within 3 blocks of it"));
    public static final SpellDef SURPRISE = reg(SpellDef.modifier("surprise", "Who Knows", 120,
            m -> m.addExtra(Extra.SURPRISE)).delays(13, 0).uses(30)
            .desc("Becomes some other dangerous spell where it ends"));
    public static final SpellDef IGNITE = reg(SpellDef.modifier("ignite", "Kindling", 5, m -> m.addIgnite(4))
            .desc("Sets what it hits on fire"));
    public static final SpellDef CRIT_BURNING = reg(SpellDef.modifier("crit_burning", "Fan the Flames", 10,
            m -> m.addCritOn(Condition.BURNING)).desc("Hits on burning creatures are always critical"));
    public static final SpellDef CRIT_WET = reg(SpellDef.modifier("crit_wet", "Wet Nerve", 10,
            m -> m.addCritOn(Condition.WET)).desc("Hits on wet creatures are always critical"));
    public static final SpellDef CRIT_OILY = reg(SpellDef.modifier("crit_oily", "Slick Cut", 10,
            m -> m.addCritOn(Condition.OILY)).desc("Hits on oily creatures are always critical"));
    public static final SpellDef CRIT_BLOODY = reg(SpellDef.modifier("crit_bloody", "Smell of Blood", 10,
            m -> m.addCritOn(Condition.BLOODY)).desc("Hits on bloody creatures are always critical"));
    public static final SpellDef CURSE_WASTING = reg(SpellDef.modifier("curse_wasting", "Wasting Curse", 30,
            m -> m.addCurse(Curse.WASTING)).desc("What it hits wastes away for 5 seconds; more of them add up"));
    public static final SpellDef CURSE_BOLTS = reg(SpellDef.modifier("curse_bolts", "Curse of Arrows", 45,
            m -> m.addCurse(Curse.BOLTS)).desc("What it hits takes a quarter more from projectiles for 5 seconds"));
    public static final SpellDef CURSE_BLASTS = reg(SpellDef.modifier("curse_blasts", "Curse of Embers", 45,
            m -> m.addCurse(Curse.BLASTS)).desc("What it hits takes a quarter more from explosions for 5 seconds"));
    public static final SpellDef CURSE_KICKS = reg(SpellDef.modifier("curse_kicks", "Curse of Boots", 45,
            m -> m.addCurse(Curse.KICKS)).desc("What it hits takes a quarter more from kicks for 5 seconds"));
    public static final SpellDef CURSE_SPARKS = reg(SpellDef.modifier("curse_sparks", "Curse of Storms", 45,
            m -> m.addCurse(Curse.SPARKS)).desc("What it hits takes a quarter more from lightning for 5 seconds"));
    public static final SpellDef PETRIFY = reg(SpellDef.modifier("petrify", "Turn to Stone", 10,
            m -> m.addExtra(Extra.PETRIFY)).desc("Kills what it hits if less than 40% of its health is left"));
    public static final SpellDef CHARM_BLIGHTED = reg(SpellDef.modifier("charm_blighted", "Sick with Love", 70,
            m -> m.addExtra(Extra.CHARM)).desc("Blighted enemies it hits fight for you for a minute"));
    public static final SpellDef RAISE_DEAD = reg(SpellDef.modifier("raise_dead", "Second Shift", 20,
            m -> m.addExtra(Extra.RAISE)).delays(3, 0).desc("Enemies that die of it get up again and help you"));
    public static final SpellDef MISFIRE = reg(SpellDef.modifier("misfire", "Loose Thread", 0,
            m -> m.addExtra(Extra.MISFIRE).scaleSpeed(1.2)).delays(-3, 0)
            .desc("Faster, and quicker to cast, but one in ten goes out at once"));
    public static final SpellDef FROM_CASTER = reg(SpellDef.modifier("from_caster", "Close to Home", 10,
            m -> m.withFromCaster().addSpread(-24.0)).desc("Starts from you, even when a trigger casts it far away"));

    // Every other projectile in the air becomes one kind.
    public static final SpellDef TURN_CATACLYSMS = reg(turn("turn_cataclysms", "All to Ruin", 400, CATACLYSM)
            .delays(33, 33).uses(2).alwaysLimited().desc("Every projectile in the air becomes a Cataclysm. Think twice"));
    public static final SpellDef TURN_SAWS = reg(turn("turn_saws", "All to Saws", 100, GREAT_SAW_DISC)
            .delays(17, 17).desc("Every projectile in the air becomes a Great Saw Disc"));
    public static final SpellDef TURN_COMETS = reg(turn("turn_comets", "All to Comets", 100, COMET_DART)
            .delays(17, 17).uses(10).desc("Every projectile in the air becomes a Comet Dart"));
    public static final SpellDef TURN_GRAVES = reg(turn("turn_graves", "All to Graves", 80, GRAVE_MARK)
            .delays(13, 13).uses(15).desc("Every projectile in the air becomes a Grave Mark"));
    public static final SpellDef TURN_VOIDS = reg(turn("turn_voids", "All to Voids", 200, HUNGRY_VOID)
            .delays(33, 33).uses(10).desc("Every projectile in the air becomes a Hungry Void"));

    // Materials: trails, lines between projectiles, and changes (cast/MatterExtras).
    public static final SpellDef TRAIL_WATER = reg(SpellDef.modifier("trail_water", "Dripping Trail", 10,
            m -> m.addExtra(Extra.TRAIL_WATER))
            .desc("Leaves water behind and soaks what it hits"));
    public static final SpellDef TRAIL_OIL = reg(SpellDef.modifier("trail_oil", "Greasy Trail", 10,
            m -> m.addExtra(Extra.TRAIL_OIL))
            .desc("Leaves oil behind and covers what it hits in it"));
    public static final SpellDef TRAIL_ACID = reg(SpellDef.modifier("trail_acid", "Biting Trail", 15,
            m -> m.addExtra(Extra.TRAIL_ACID))
            .desc("Leaves drops of acid behind"));
    public static final SpellDef TRAIL_SLUDGE = reg(SpellDef.modifier("trail_sludge", "Foul Trail", 10,
            m -> m.addExtra(Extra.TRAIL_SLUDGE))
            .desc("Leaves blight sludge behind and blights what it hits"));
    public static final SpellDef TRAIL_POWDER = reg(SpellDef.modifier("trail_powder", "Powder Trail", 10,
            m -> m.addExtra(Extra.TRAIL_POWDER))
            .desc("Leaves black powder behind. Mind the sparks"));
    public static final SpellDef LINE_FIRE = reg(SpellDef.modifier("line_fire", "Burning Line", 15,
            m -> m.addExtra(Extra.LINE_FIRE))
            .desc("Fire runs between this and others that have it"));
    public static final SpellDef LINE_SPARKS = reg(SpellDef.modifier("line_sparks", "Crackling Line", 15,
            m -> m.addExtra(Extra.LINE_SPARKS))
            .desc("Lightning runs between this and others that have it"));
    public static final SpellDef LINE_POWDER = reg(SpellDef.modifier("line_powder", "Powder Line", 15,
            m -> m.addExtra(Extra.LINE_POWDER))
            .desc("Black powder falls between this and others that have it"));
    public static final SpellDef LINE_SLUDGE = reg(SpellDef.modifier("line_sludge", "Foul Line", 15,
            m -> m.addExtra(Extra.LINE_SLUDGE))
            .desc("Blight sludge falls between this and others that have it"));
    public static final SpellDef WATER_TO_SLUDGE = reg(SpellDef.modifier("water_to_sludge", "Water to Sludge", 30,
            m -> m.addExtra(Extra.WATER_TO_SLUDGE)).delays(3, 0)
            .desc("Water it passes turns to blight sludge"));
    public static final SpellDef BLOOD_TO_ACID = reg(SpellDef.modifier("blood_to_acid", "Blood to Acid", 30,
            m -> m.addExtra(Extra.BLOOD_TO_ACID)).delays(3, 0)
            .desc("Blood it passes turns to acid"));
    public static final SpellDef MOLTEN_TO_BLOOD = reg(SpellDef.modifier("molten_to_blood", "Molten Rock to Blood", 30,
            m -> m.addExtra(Extra.MOLTEN_TO_BLOOD)).delays(3, 0)
            .desc("Molten rock it passes turns to blood"));
    public static final SpellDef SLUDGE_TO_ACID = reg(SpellDef.modifier("sludge_to_acid", "Sludge to Acid", 50,
            m -> m.addExtra(Extra.SLUDGE_TO_ACID)).delays(3, 0)
            .desc("Blight sludge it passes turns to acid"));
    public static final SpellDef LIQUID_TO_BLASTS = reg(SpellDef.modifier("liquid_to_blasts", "Bursting Waters", 40,
            m -> m.addExtra(Extra.LIQUID_TO_BLASTS)).delays(7, 0)
            .desc("Any liquid it passes explodes"));
    public static final SpellDef GROUND_TO_SAND = reg(SpellDef.modifier("ground_to_sand", "Ground to Sand", 70,
            m -> m.addExtra(Extra.GROUND_TO_SAND)).delays(20, 0).uses(8)
            .desc("Ground it passes turns to loose sand"));
    public static final SpellDef STRANGE_CHANGE = reg(SpellDef.modifier("strange_change", "Strange Change", 80,
            m -> m.addExtra(Extra.STRANGE_CHANGE)).delays(7, 0).uses(8)
            .desc("Liquids and powders it passes all turn into something, never the same"));
    public static final SpellDef EAT_GROUND = reg(SpellDef.modifier("eat_ground", "Hungry Path", 120,
            m -> m.addExtra(Extra.EAT_GROUND)).uses(10)
            .desc("Eats the ground around it as it flies"));
    public static final SpellDef CRUMBLE = reg(SpellDef.modifier("crumble", "Loose Ends", 45,
            m -> m.addExtra(Extra.CRUMBLE)).uses(15)
            .desc("The ground where it ends falls down"));
    public static final SpellDef OOZE_BLAST = reg(SpellDef.modifier("ooze_blast", "Popping Ooze", 20,
            m -> m.addExtra(Extra.OOZE_BLAST))
            .desc("Creatures covered in ooze explode when hit"));
    public static final SpellDef OOZE_BLAST_GREAT = reg(SpellDef.modifier("ooze_blast_great", "Bursting Ooze", 200,
            m -> m.addExtra(Extra.OOZE_BLAST_GREAT)).uses(20)
            .desc("Creatures covered in ooze explode when hit, and how"));
    public static final SpellDef SPIRIT_BLAST = reg(SpellDef.modifier("spirit_blast", "Strong Drink", 20,
            m -> m.addExtra(Extra.SPIRIT_BLAST))
            .desc("Creatures covered in spirits explode when hit"));
    public static final SpellDef SPIRIT_BLAST_GREAT = reg(SpellDef.modifier("spirit_blast_great", "Last Round", 200,
            m -> m.addExtra(Extra.SPIRIT_BLAST_GREAT)).uses(20)
            .desc("Creatures covered in spirits explode when hit, and how"));
    public static final SpellDef TURN_ACID = reg(turn("turn_acid", "All to Acid", 200, ACID_BALL).delays(33, 33)
            .desc("Every projectile in the air becomes an Acid Ball"));

    // Colours: free, and a little quicker to cast.
    public static final SpellDef TINT_RED = reg(tint("tint_red", "Red Sheen", Tint.RED, "Makes a projectile red"));
    public static final SpellDef TINT_ORANGE = reg(tint("tint_orange", "Orange Sheen", Tint.ORANGE, "Makes a projectile orange"));
    public static final SpellDef TINT_YELLOW = reg(tint("tint_yellow", "Yellow Sheen", Tint.YELLOW, "Makes a projectile yellow"));
    public static final SpellDef TINT_GREEN = reg(tint("tint_green", "Green Sheen", Tint.GREEN, "Makes a projectile green"));
    public static final SpellDef TINT_BLUE = reg(tint("tint_blue", "Blue Sheen", Tint.BLUE, "Makes a projectile blue"));
    public static final SpellDef TINT_PURPLE = reg(tint("tint_purple", "Purple Sheen", Tint.PURPLE, "Makes a projectile purple"));
    public static final SpellDef TINT_RAINBOW = reg(tint("tint_rainbow", "Rainbow Sheen", Tint.RAINBOW,
            "Makes a projectile every colour in turn"));
    public static final SpellDef TINT_NONE = reg(tint("tint_none", "Unseen", Tint.INVISIBLE,
            "Nobody sees the projectile until it hits"));
    public static final SpellDef TRAIL_RAINBOW = reg(SpellDef.modifier("trail_rainbow", "Rainbow Trail", 0,
            m -> m.addExtra(Extra.RAINBOW_TRAIL)).desc("Draws a rainbow behind it"));

    public static final SpellDef CHARGE = reg(SpellDef.modifier("charge", "Live Wire", 8,
            m -> m.addCharge(1))
            .desc("Shocks what it hits, and one more creature nearby"));
    public static final SpellDef CROWD_POWER = reg(SpellDef.modifier("crowd_power", "The More the Merrier", 110,
            m -> m.addExtra(Extra.CROWD_POWER)).delays(7, 0)
            .desc("More damage for every foe around you, the bigger the more"));
    public static final SpellDef BOUNCE_RAY = reg(SpellDef.modifier("bounce_ray", "Mirror Light", 30,
            m -> m.addExtra(Extra.BOUNCE_RAY).addBounces(1).addRecoil(0.02)).delays(4, 0)
            .desc("Fires a light ray at each bounce; bounces once more"));
    public static final SpellDef THROW_RAYS = reg(SpellDef.modifier("throw_rays", "Lighthouse", 110,
            m -> m.addExtra(Extra.THROW_RAYS)).uses(16)
            .desc("Fires light rays all around as it flies"));
    public static final SpellDef ORBIT_RAYS = reg(SpellDef.modifier("orbit_rays", "Spokes of Light", 100,
            m -> m.addExtra(Extra.ORBIT_RAYS))
            .desc("Four light rays turn round it as it flies"));
    public static final SpellDef SHIELDED = reg(SpellDef.modifier("shielded", "Spell Shield", 5,
            m -> m.addExtra(Extra.SHIELD).scaleSpeed(0.4))
            .desc("Slow, but turns away foes' shots that come at its front"));
    public static final SpellDef STEADY = reg(SpellDef.row("steady", "Slow and Sure", SpellKind.MODIFIER, 0,
            RowEffect.STEADY).desc("The staff recharges in exactly 1.5 seconds; less kick"));

    public static final SpellDef HOMING_STAFF = reg(SpellDef.modifier("homing_staff", "Treasure Sense", 200,
            m -> m.addPath(Path.SEEK_STAFF)).desc("Projectiles fly to the nearest staff that lies about"));
    public static final SpellDef BOUNCE_BEAMS = reg(SpellDef.modifier("bounce_beams", "Glass Edge", 40,
            m -> m.addExtra(Extra.BOUNCE_BEAMS).addBounces(1).addRecoil(0.02)).delays(4, 0)
            .desc("Two beams stand at each bounce for a moment; bounces once more"));
    public static final SpellDef THROW_VINES = reg(SpellDef.modifier("throw_vines", "Bramble Heart", 110,
            m -> m.addExtra(Extra.THROW_VINES)).uses(16).desc("Vines lash out all around it as it flies"));
    public static final SpellDef CLING_VINES = reg(SpellDef.modifier("cling_vines", "Bramble Host", 90,
            m -> m.addExtra(Extra.CLING_VINES)).uses(20).desc("Vines lash out from who it hits, for 10 seconds"));
    public static final SpellDef WIDER_BEAMS = reg(SpellDef.modifier("wider_beams", "Bigger Lens", 10,
            Mods::widerBeams).desc("Rays of lanterns and beams are wider, longer and stronger"));
    public static final SpellDef CRACKERS = reg(SpellDef.modifier("crackers", "Firecracker", 15,
            m -> m.addExtra(Extra.CRACKERS)).desc("Crackling powder goes off where it ends"));
    public static final SpellDef LIGHT = reg(SpellDef.modifier("light", "Lamplight", 1,
            m -> m.addExtra(Extra.LIGHT)).desc("A projectile lights up what is around it"));

    // At work as long as the staff is held (Passive).
    public static final SpellDef TORCH = reg(passive("torch", "Staff Light", "Your staff shines while you hold it"));
    public static final SpellDef SPARK_TORCH = reg(passive("spark_torch", "Crackling Light",
            "Shines brighter, but shocks whoever comes close. Stay dry"));
    public static final SpellDef WARD = reg(passive("ward", "Turning Ward",
            "Turns away foes' shots while you hold the staff, a few at a time"));
    public static final SpellDef FRONT_WARD = reg(passive("front_ward", "Turning Shield",
            "Turns away foes' shots that come from ahead, a few at a time"));
    public static final SpellDef WISP = reg(passive("wisp", "Loyal Wisp",
            "A wisp shoots at foes while you hold the staff, harder the more you are hurt"));

    // Notes: they do nothing but sound. A pipe has eight, a harp five.
    public static final SpellDef PIPE_C = reg(note("pipe", "Pipe", "c", "C", 6));
    public static final SpellDef PIPE_D = reg(note("pipe", "Pipe", "d", "D", 8));
    public static final SpellDef PIPE_E = reg(note("pipe", "Pipe", "e", "E", 10));
    public static final SpellDef PIPE_F = reg(note("pipe", "Pipe", "f", "F", 11));
    public static final SpellDef PIPE_G = reg(note("pipe", "Pipe", "g", "G", 13));
    public static final SpellDef PIPE_A = reg(note("pipe", "Pipe", "a", "A", 15));
    public static final SpellDef PIPE_B = reg(note("pipe", "Pipe", "b", "B", 17));
    public static final SpellDef PIPE_HIGH_C = reg(note("pipe", "Pipe", "high_c", "High C", 18));
    public static final SpellDef HARP_D = reg(note("harp", "Harp", "d", "D", 8));
    public static final SpellDef HARP_E = reg(note("harp", "Harp", "e", "E", 10));
    public static final SpellDef HARP_G = reg(note("harp", "Harp", "g", "G", 13));
    public static final SpellDef HARP_A = reg(note("harp", "Harp", "a", "A", 15));
    public static final SpellDef HARP_HIGH_C = reg(note("harp", "Harp", "high_c", "High C", 18));

    public static final SpellDef NOWHERE = reg(SpellDef.bolt("nowhere", "Nowhere", 0,
            new BoltParams(0.0, 7, 0.0, 0.0, 0, "void").effect(BoltParams.Effect.VANISH, 0.0).flight(Flight::ghostly))
            .as(SpellKind.OTHER).delays(200, 200).uses(25)
            .desc("For a moment you are not there. Mind that you come back"));
    public static final SpellDef LAST_PAGE = reg(SpellDef.bolt("last_page", "The Last Page", 600,
            new BoltParams(0.0, 1400, 0.0, 0.0, 0, "overflow").effect(BoltParams.Effect.FINALE, 0.0).flight(Flight::ghostly))
            .as(SpellKind.OTHER).delays(33, 33).uses(1).alwaysLimited().desc("Don't"));

    // Power for a price (RowSpells).
    public static final SpellDef RANDOM_DAMAGE = reg(SpellDef.row("random_damage", "Gamble", SpellKind.MODIFIER, 15,
            RowEffect.RANDOM_DAMAGE).delays(2, 0).desc("From 15 damage less to 20 more"));
    public static final SpellDef MANA_TO_DAMAGE = reg(SpellDef.row("mana_to_damage", "Pour It All In", SpellKind.MODIFIER,
            0, RowEffect.MANA_TO_DAMAGE).delays(5, 4).uses(20)
            .desc("Turns all but 40 of the staff's mana into damage"));
    public static final SpellDef HEALTH_TO_DAMAGE = reg(SpellDef.row("health_to_damage", "Blood Price", SpellKind.UTILITY,
            20, RowEffect.HEALTH_TO_DAMAGE).desc("Takes a fifth of your health; the more you have, the more damage"));
    public static final SpellDef GOLD_TO_DAMAGE = reg(SpellDef.row("gold_to_damage", "Golden Argument",
            SpellKind.UTILITY, 30, RowEffect.GOLD_TO_DAMAGE)
            .desc("Spends a twentieth of your gold, at least 10; the more, the more damage"));
    public static final SpellDef HEALTH_TO_MANA = reg(SpellDef.row("health_to_mana", "Bloodletting", SpellKind.UTILITY,
            -90, RowEffect.HEALTH_TO_MANA).delays(-7, -7)
            .desc("Gives 90 mana for 4 health; casts and recharges faster"));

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

    public static final SpellDef OCTUPLE_SPELL = reg(SpellDef.multicast("octuple_spell", "Eightfold Spell", 30, 8)
            .delays(8, 0).desc("Casts 8 spells at once"));
    public static final SpellDef CAST_ALL = reg(SpellDef.multicast("cast_all", "Empty the Staff", 50,
            SpellDef.DRAW_ALL).delays(8, 0).uses(30).desc("Casts every spell after it at once"));
    public static final SpellDef QUADRUPLE_SCATTER = reg(SpellDef.scatter("quadruple_scatter",
            "Quadruple Scatter Spell", 2, 4, 40.0).desc("Casts 4 spells at once, spread wider"));
    // Formations: each spell leaves at its own angle (Formation), level with the ground when you aim level.
    public static final SpellDef FORMATION_BACK = reg(formation("formation_back", "Watch Your Back", 0, 2, 180.0,
            -5.0).desc("Casts 2 spells: one ahead, one behind"));
    public static final SpellDef FORMATION_FORK = reg(formation("formation_fork", "Forked Cast", 2, 2, 45.0,
            -8.0).desc("Casts 2 spells: one to each side of your aim"));
    public static final SpellDef FORMATION_CROSS = reg(formation("formation_cross", "Crossroads", 3, 3, 90.0,
            -8.0).desc("Casts 3 spells: ahead, left and right"));
    public static final SpellDef FORMATION_TRIDENT = reg(formation("formation_trident", "Trident Cast", 3, 3, 20.0,
            -5.0).desc("Casts 3 spells in a narrow fan"));
    public static final SpellDef FORMATION_STAR = reg(formation("formation_star", "Star Cast", 5, 5, 180.0,
            -12.0).desc("Casts 5 spells, evenly all around you"));
    public static final SpellDef FORMATION_RING = reg(formation("formation_ring", "Ring Cast", 6, 6, 180.0,
            -15.0).desc("Casts 6 spells, evenly all around you"));

    // ---- The row itself (RowSpells) ----
    public static final SpellDef IF_FOES = reg(SpellDef.row("if_foes", "If Surrounded", 0, RowEffect.IF_FOES)
            .desc("Casts the next part only with 8 or more foes near"));
    public static final SpellDef IF_PROJECTILES = reg(SpellDef.row("if_projectiles", "If Under Fire", 0, RowEffect.IF_PROJECTILES)
            .desc("Casts the next part only with 12 or more projectiles near"));
    public static final SpellDef IF_WOUNDED = reg(SpellDef.row("if_wounded", "If Wounded", 0, RowEffect.IF_WOUNDED)
            .desc("Casts the next part only below 30% health"));
    public static final SpellDef IF_OTHER_TIME = reg(SpellDef.row("if_other_time", "Take Turns", 0, RowEffect.IF_OTHER_TIME)
            .desc("Casts the next part every other time"));
    public static final SpellDef IF_ELSE = reg(SpellDef.row("if_else", "Or Else", 0, RowEffect.ELSE)
            .desc("From here on: cast when the If before it is not met"));
    public static final SpellDef IF_END = reg(SpellDef.row("if_end", "Either Way", 0, RowEffect.END_IF)
            .desc("Ends the part of an If; spells after it are always cast"));
    public static final SpellDef COPY_FIRST = reg(SpellDef.row("copy_first", "First Echo", 35, RowEffect.COPY_FIRST).delays(5, 0)
            .desc("Casts the first spell of the row again"));
    public static final SpellDef COPY_LAST = reg(SpellDef.row("copy_last", "Last Echo", 35, RowEffect.COPY_LAST).delays(5, 0)
            .desc("Casts the last spell of the row as well"));
    public static final SpellDef COPY_NEXT_TWO = reg(SpellDef.row("copy_next_two", "Twin Echo", 80, RowEffect.COPY_NEXT_TWO).delays(12, 0)
            .desc("Casts copies of the next two spells, which stay in the row"));
    public static final SpellDef COPY_ALL = reg(SpellDef.row("copy_all", "Grand Echo", 280, RowEffect.COPY_ALL).delays(17, 0)
            .desc("Casts a copy of every spell on the staff"));
    public static final SpellDef COPY_MODIFIERS = reg(SpellDef.row("copy_modifiers", "Echo of Change", 110, RowEffect.COPY_MODIFIERS).delays(17, 0)
            .desc("Applies every modifier on the staff"));
    public static final SpellDef COPY_PROJECTILES = reg(SpellDef.row("copy_projectiles", "Echo of Force", 110, RowEffect.COPY_PROJECTILES).delays(17, 0)
            .desc("Casts a copy of every projectile on the staff"));
    public static final SpellDef COPY_STANDING = reg(SpellDef.row("copy_standing", "Echo of Place", 110,
            RowEffect.COPY_STANDING).delays(10, 0)
            .desc("Casts a copy of every spell on the staff that stays in place"));
    public static final SpellDef COPY_BORROWED = reg(SpellDef.row("copy_borrowed", "Borrowed Echo", 10, RowEffect.COPY_BORROWED)
            .desc("Casts a random spell from another staff you carry"));
    public static final SpellDef COPY_SHOT = reg(SpellDef.row("copy_shot", "Encore", 220, RowEffect.COPY_SHOT).delays(7, 7)
            .desc("Casts everything before it in this cast again"));
    public static final SpellDef SPLIT_2 = reg(SpellDef.row("split_2", "Split in Two", 35, RowEffect.SPLIT_2).delays(7, 0)
            .changes(m -> m.addDamage(-1.5).shrinkAddedBlast(0.3).withPattern(5.0))
            .desc("Casts the next spell 2 times, each weaker"));
    public static final SpellDef SPLIT_3 = reg(SpellDef.row("split_3", "Split in Three", 50, RowEffect.SPLIT_3).delays(12, 0)
            .changes(m -> m.addDamage(-3.0).shrinkAddedBlast(0.6).withPattern(5.0))
            .desc("Casts the next spell 3 times, each weaker"));
    public static final SpellDef SPLIT_4 = reg(SpellDef.row("split_4", "Split in Four", 70, RowEffect.SPLIT_4).delays(17, 0)
            .changes(m -> m.addDamage(-4.5).shrinkAddedBlast(1.2).withPattern(5.0))
            .desc("Casts the next spell 4 times, each weaker"));
    public static final SpellDef SPLIT_10 = reg(SpellDef.row("split_10", "Split in Ten", 200, RowEffect.SPLIT_10).delays(27, 7)
            .changes(m -> m.addDamage(-11.0).shrinkAddedBlast(2.4).withPattern(5.0)).uses(5)
            .desc("Casts the next spell 10 times, each weaker"));
    public static final SpellDef REFRESH = reg(SpellDef.row("refresh", "Turn the Page", 20, RowEffect.REFRESH).delays(0, -8)
            .desc("Puts all spells back in the row: no recharge"));

    public static final SpellDef RANDOM_SPELL = reg(SpellDef.row("random_spell", "Wild Card", 5, RowEffect.RANDOM_SPELL)
            .desc("Casts any spell at all"));
    public static final SpellDef RANDOM_PROJECTILE = reg(SpellDef.row("random_projectile", "Wild Shot", 20, RowEffect.RANDOM_PROJECTILE)
            .desc("Casts any projectile"));
    public static final SpellDef RANDOM_STANDING = reg(SpellDef.row("random_standing", "Wild Place", 20,
            RowEffect.RANDOM_STANDING)
            .desc("Casts any spell that stays in place"));
    public static final SpellDef RANDOM_MODIFIER = reg(SpellDef.row("random_modifier", "Wild Change", 20, RowEffect.RANDOM_MODIFIER)
            .desc("Applies any modifier to the next spell"));
    public static final SpellDef COPY_RANDOM = reg(SpellDef.row("copy_random", "Stray Echo", 20, RowEffect.COPY_RANDOM)
            .desc("Casts a copy of a random spell on the staff"));
    public static final SpellDef COPY_RANDOM_THRICE = reg(SpellDef.row("copy_random_thrice", "Stubborn Echo", 45, RowEffect.COPY_RANDOM_THREE_TIMES)
            .desc("Casts a copy of one random spell on the staff three times"));
    public static final SpellDef COPY_THREE_RANDOM = reg(SpellDef.row("copy_three_random", "Three Stray Echoes", 40, RowEffect.COPY_THREE_RANDOM)
            .desc("Casts copies of three random spells on the staff"));
    // The next projectile several times over, each for its mana, in a formation.
    public static final SpellDef TWIN_BACK = reg(moreOfNext("twin_back", "Mirror Shot", 35, 2, 180.0).uses(30)
            .desc("2 of the next projectile: one ahead, one behind"));
    public static final SpellDef TWIN_FORK = reg(moreOfNext("twin_fork", "Forked Shot", 35, 2, 45.0).uses(30)
            .desc("2 of the next projectile: one to each side of your aim"));
    public static final SpellDef TRIPLET_CROSS = reg(moreOfNext("triplet_cross", "Crossing Shot", 55, 3, 90.0).uses(25)
            .desc("3 of the next projectile: ahead, left and right"));
    public static final SpellDef TRIPLET_FAN = reg(moreOfNext("triplet_fan", "Fanned Shot", 65, 3, 20.0).uses(20)
            .desc("3 of the next projectile in a narrow fan"));
    public static final SpellDef QUADRUPLET = reg(moreOfNext("quadruplet", "Fourfold Shot", 85, 4, 180.0).uses(20)
            .desc("4 of the next projectile, evenly all around you"));
    public static final SpellDef QUINTUPLET = reg(moreOfNext("quintuplet", "Fivefold Shot", 105, 5, 180.0).uses(20)
            .desc("5 of the next projectile, evenly all around you"));
    public static final SpellDef SEXTUPLET = reg(moreOfNext("sextuplet", "Sixfold Shot", 125, 6, 180.0).uses(20)
            .desc("6 of the next projectile, evenly all around you"));

    private static SpellDef moreOfNext(String id, String name, int mana, int count, double pattern) {
        return SpellDef.row(id, name, SpellKind.UTILITY, mana, RowEffect.MORE_OF_NEXT).count(count)
                .changes(m -> m.withPattern(pattern));
    }

    private static SpellDef formation(String id, String name, int mana, int draw, double pattern, double spread) {
        return SpellDef.multicast(id, name, mana, draw).changes(m -> m.withPattern(pattern).addSpread(spread));
    }

    private Spells() {
    }

    /** The spell with this id, or null. */
    public static SpellDef get(String id) {
        return REGISTRY.get(id);
    }

    public static Collection<SpellDef> all() {
        return REGISTRY.values();
    }

    /**
     * Spells of a kind (null for every kind, sorted by kind) whose name, description or id holds every word of a text;
     * for the staff screen's list.
     */
    public static List<SpellDef> matching(SpellKind kind, String text) {
        String[] words = text.toLowerCase(java.util.Locale.ROOT).strip().split("\\s+");
        return all().stream()
                .filter(d -> kind == null || d.kind() == kind)
                .filter(d -> {
                    String in = (d.displayName() + ' ' + d.description() + ' ' + d.id()).toLowerCase(java.util.Locale.ROOT);
                    return java.util.Arrays.stream(words).allMatch(in::contains);
                })
                .sorted(java.util.Comparator.comparing(SpellDef::kind))
                .toList();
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
