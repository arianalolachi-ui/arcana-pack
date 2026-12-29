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

    public static final SpellDef HEAVY_SPREAD = reg(SpellDef.modifier("heavy_spread", "Wild Aim", 2,
            m -> m.addSpread(300.0)).delays(-3, -6).desc("Casts and recharges faster, but flies off anywhere"));
    public static final SpellDef QUICK_RECHARGE = reg(SpellDef.modifier("quick_recharge", "Quick Recharge", 12,
            m -> m).delays(-3, -8).desc("Shorter cast delay and recharge"));
    public static final SpellDef LONG_LIFE = reg(SpellDef.modifier("long_life", "Lasting Magic", 35,
            m -> m.addLifetime(30)).delays(4, 0).desc("Projectiles last 1.5 s longer"));
    public static final SpellDef SHORT_LIFE = reg(SpellDef.modifier("short_life", "Brief Magic", 8,
            m -> m.addLifetime(-14)).delays(-5, 0).desc("Projectiles end 0.7 s sooner; casts faster"));
    public static final SpellDef INSTANT_END = reg(SpellDef.modifier("instant_end", "Blink of Magic", 1,
            m -> m.scaleLifetime(0.0)).delays(-5, 0).desc("Projectiles end almost at once; casts faster"));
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
            TriggerKind.END).desc("The next projectile is free and casts the spell after it wherever it ends"));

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

    // Power for a price (RowSpells).
    public static final SpellDef RANDOM_DAMAGE = reg(SpellDef.row("random_damage", "Gamble", SpellKind.MODIFIER, 15,
            RowEffect.RANDOM_DAMAGE).delays(2, 0).desc("From 15 damage less to 20 more"));
    public static final SpellDef MANA_TO_DAMAGE = reg(SpellDef.row("mana_to_damage", "Pour It All In", SpellKind.MODIFIER,
            0, RowEffect.MANA_TO_DAMAGE).delays(5, 4).uses(20)
            .desc("Turns all but 40 of the staff's mana into damage"));
    public static final SpellDef HEALTH_TO_DAMAGE = reg(SpellDef.row("health_to_damage", "Blood Price", SpellKind.UTILITY,
            20, RowEffect.HEALTH_TO_DAMAGE).desc("Takes a fifth of your health; the more you have, the more damage"));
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
