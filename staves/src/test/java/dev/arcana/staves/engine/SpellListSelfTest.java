package dev.arcana.staves.engine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Checks on the list of projectile spells itself (docs/SPELLS.md). Run by {@link EngineSelfTest}. */
final class SpellListSelfTest {

    /** Every spell whose blast also hurts whoever cast it, in registry order. */
    static final List<String> HURT_THEIR_CASTER = List.of(
            "fire_bolt", "bomb", "fire_bolt_trigger", "blast_stick", "glimmer_charge", "pressure_crystal",
            "pressure_crystal_end", "sleeping_crystal", "sleeping_crystal_end", "comet_dart", "comet",
            "great_comet", "great_fire_bolt", "vast_fire_bolt", "ember_drop", "rising_flame", "ember_flask",
            "hallowed_bomb", "cataclysm", "held_light", "dawn_lance",
            "blazing_ball", "rime_ball", "storm_ball", "thunder_strike", "loose_lightning", "grave_mark",
            "great_grave_mark", "plain_burst", "pale_burst", "flame_burst", "thunder_burst",
            "festival_comet", "seeking_comet", "powder_crate", "great_powder_crate", "fire_keg",
            "burst_geese", "volatile_elk", "runaway_cart",
            "blight_burst", "spirit_burst");

    private static final Path ICONS =
            Path.of("src/main/resources/assets/arcana_staves/textures/gui/sprites/spell");

    private SpellListSelfTest() {
    }

    static void run(BiConsumer<Boolean, String> check) {
        barriers(check);
        matters(check);
        List<SpellDef> bolts = Spells.all().stream().filter(d -> d.bolt() != null).toList();
        List<String> wrong = new ArrayList<>();
        for (SpellDef d : bolts) {
            BoltParams b = d.bolt();
            boolean trigger = d.trigger() != TriggerKind.NONE;
            boolean ok = d.manaCost() >= 0 && b.speed() >= 0 && b.speed() <= 3.5 && b.lifetimeTicks() > 0
                    && b.flight().count() >= 1 && b.flight().count() <= 8 && b.flight().accel() > 0.5
                    && b.explosion() <= 7.0 && trigger == d.draw() > 0
                    && (trigger || !d.displayName().contains(" with "))
                    && (d.kind() != SpellKind.PROJECTILE || d == Spells.HOLLOW_SHELL || trigger == d.displayName().contains(" with "));
            if (!ok) {
                wrong.add(d.id());
            }
        }
        check.accept(wrong.isEmpty(), "list: numbers within what the game can do: " + wrong);
        check.accept(Spells.all().stream().map(SpellDef::displayName).distinct().count() == Spells.all().size(),
                "list: no two spells share a name");
        // The icons are only there when the test runs from the mod's folder (Gradle does).
        if (Files.isDirectory(ICONS)) {
            List<String> bare = Spells.ids().stream().filter(id -> !Files.exists(ICONS.resolve(id + ".png"))).toList();
            check.accept(bare.isEmpty(), "list: every spell has an icon: " + bare);
        }

        // A trigger version is its plain spell with a payload: same bolt, same changes, dearer.
        for (SpellDef[] pair : new SpellDef[][] {{Spells.HAMMER_BOLT, Spells.HAMMER_BOLT_TRIGGER},
                {Spells.CRACKLE, Spells.CRACKLE_TIMER}, {Spells.MAGIC_ARROW, Spells.MAGIC_ARROW_TIMER}}) {
            check.accept(pair[0].bolt().equals(pair[1].bolt()) && pair[0].castDelayDelta() == pair[1].castDelayDelta()
                    && pair[0].modifier() == pair[1].modifier() && pair[1].manaCost() > pair[0].manaCost()
                    && pair[0].trigger() == TriggerKind.NONE, "list: " + pair[1].id() + " is its plain spell plus a trigger");
        }

        // What a field sends out it needs to have, and a field that ends must not burst into the same again.
        check.accept(bolts.stream().allMatch(d -> !d.bolt().area().sends() || d.bolt().shards() != null),
                "list: what sends out shards has some");
        check.accept(bolts.stream().filter(d -> d.kind() == SpellKind.AREA && d.bolt().speed() > 0).map(SpellDef::id)
                .toList().equals(List.of("endless_hunger", "endless_overflow", "fly_swarm", "ember_swarm", "wasp_swarm",
                        "faithful_fly")), "list: static projectiles stand still, but for the giant holes and the swarms");
        check.accept(Spells.FARTHER_CAST.bolt().lifetimeTicks() == 10
                && Spells.FARTHER_CAST.bolt().flight().equals(Spells.FAR_CAST.bolt().flight()), "list: farther, same flight");

        // Only what lies on the ground can wait there or be kicked, and what waits says so in one place.
        List<String> restless = bolts.stream().filter(d -> d.bolt().area().waits() && !d.bolt().flight().rests())
                .map(SpellDef::id).toList();
        check.accept(restless.isEmpty(), "list: what lies in wait comes to rest first: " + restless);
        check.accept(bolts.stream().filter(d -> d.bolt().explosion() > 2.7).allMatch(SpellDef::limited),
                "list: every blast larger than a fire bolt's has limited uses");
        check.accept(Spells.GLIMMER_CHARGE.bolt().shards().count() == 10
                && Spells.GLIMMER_CHARGE.bolt().bounce(1).shards() != null, "list: changing a bolt keeps its shards");

        // The twin trigger carries the next two spells, and they are one payload.
        StaffStats staff = StaffTier.ADEPT.stats();
        ShotResult twin = Shot.fire(staff, Spells.deck(List.of("spark_bolt_twin", "crackle", "gust", "quarrel")),
                WandState.START, 100);
        check.accept(twin.emissions().size() == 1 && twin.emissions().get(0).payload().stream().map(e -> e.spell().id())
                .toList().equals(List.of("crackle", "gust")) && twin.next().pos() == 3, "list: a twin trigger draws two");

        // Changing one thing about a flight leaves the rest alone.
        Flight f = Flight.PLAIN.accel(0.9).pierce(2).size(0.4).volley(3, 9.0).rehit(5).knockback(1.0).homing(0.5)
                .growth(0.1);
        check.accept(f.equals(new Flight(0.9, 2, 0.4, 3, 9.0, 5, 1.0, 0.5, false, false, false, 0.1, false, 0.0)),
                "list: every change to a flight sticks: " + f);
        check.accept(Flight.PLAIN.running(0.3).growth(0.1).recklessly().equals(
                new Flight(1.0, 0, 0.0, 1, 0.0, 0, 0.0, 0.0, true, false, false, 0.1, true, 0.3)), "list: a runner stays one");
        BoltParams b = Spells.SPLINTER_VOLLEY.bolt().bounce(4).explode(1.0, false).hurtsCaster()
                .effect(BoltParams.Effect.DIG, 1.0);
        check.accept(b.flight().count() == 3 && b.bounces() == 4, "list: changing a bolt keeps its flight");
    }

    /** Every material is one the materials mod has, and no spell makes a flood of it at once. */
    private static void matters(BiConsumer<Boolean, String> check) {
        Path blocks = Path.of("../materials/src/main/resources/assets/arcana_materials/blockstates");
        List<String> wrong = new ArrayList<>();
        for (SpellDef d : Spells.all()) {
            Matter m = d.bolt() == null ? null : d.bolt().matter();
            if (m == null) {
                continue;
            }
            boolean known = m.how() == Matter.How.SUCK ? List.of("powder", "liquid").contains(m.block())
                    : !Files.isDirectory(blocks) || Files.exists(blocks.resolve(m.block() + ".json"));
            if (!known || m.every() < 1 || m.radius() > 8.0 || m.cells() > 20.0) {
                wrong.add(d.id());
            }
        }
        check.accept(wrong.isEmpty(), "matter: known materials, in measure: " + wrong);
        check.accept(Spells.OIL_CLOUD.lasting(5).bolt().matter().equals(Spells.OIL_CLOUD.bolt().matter())
                && Spells.ACID_BALL.bolt().bounce(2).explode(1.0, true).hurtsCaster().eats(1.0, 2).matter() != null,
                "matter: a changed bolt keeps it");
    }

    /** What a barrier touches: boxes of a person's size around it. */
    private static void barriers(BiConsumer<Boolean, String> check) {
        Area floor = new Area(Area.Kind.FLOOR, 5.0, 2, 20.0, 0.0);
        check.accept(floor.touches(3, 0.5, -3, 0.3, 0.9, 0.3, 1, 0) && !floor.touches(3, 1.2, -3, 0.3, 0.9, 0.3, 1, 0)
                && !floor.touches(5.5, 0, 0, 0.3, 0.9, 0.3, 1, 0), "barrier: a floor reaches its edge, not above");
        Area wall = new Area(Area.Kind.WALL, 5.0, 2, 20.0, 0.0);
        check.accept(wall.touches(0.3, 2, 4, 0.3, 0.9, 0.3, 1, 0) && !wall.touches(4, 2, 0.3, 0.3, 0.9, 0.3, 1, 0)
                && wall.touches(4, 2, 0.3, 0.3, 0.9, 0.3, 0, 1), "barrier: a wall stands across the way it was cast");
        double d = Math.sqrt(0.5);
        check.accept(wall.touches(3, 0, -3, 0.3, 0.9, 0.3, d, d) && !wall.touches(3, 0, 3, 0.3, 0.9, 0.3, d, d),
                "barrier: a slanted wall too");
        Area cage = new Area(Area.Kind.CAGE, 4.4, 2, 20.0, 0.0);
        check.accept(!cage.touches(0, 0, 0, 0.3, 0.9, 0.3, 1, 0) && cage.touches(4.2, 0, 0, 0.3, 0.9, 0.3, 1, 0)
                && cage.touches(0, -3.8, 0, 0.3, 0.9, 0.3, 1, 0) && !cage.touches(6, 0, 0, 0.3, 0.9, 0.3, 1, 0),
                "barrier: a cage hurts at its sides, not inside");

        Guard ball = Guard.of(new Area(Area.Kind.SHIELD, 3.0, 1, 50.0, 0.0));
        check.accept(!ball.stops(0, 0, 0, 5, 0, 0, 10) && !ball.stops(5, 0, 0, 1, 0, 0, 10) && !ball.stops(5, 0, 0, -1, 0, 0, 10),
                "shield: what is inside, leaves or isn't there yet flies on");
        check.accept(ball.stops(3.5, 0, 0, -8, 0, 0, 40) && !ball.spent() && ball.stops(0, 4, 0, 0, -2, 0, 40) && ball.spent()
                && !ball.stops(0, 4, 0, 0, -2, 0, 1), "shield: fast ones too, until its energy is gone");
        Guard ring = Guard.of(new Area(Area.Kind.RING, 1.8, 1, 4.0, 0.0));
        check.accept(ring.parts() == 4 && ring.stops(3, 0, 0, -1, 0, 0, 30) && !ring.up(0) && ring.up(1) && !ring.spent(),
                "shield: each ball of a ring has its own energy");
        for (int i = 0; i < 100; i++) {
            ring.tick();
        }
        check.accept(ring.up(0), "shield: a ring's come back");
    }
}
