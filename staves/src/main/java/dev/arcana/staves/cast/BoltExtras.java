package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Area;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Flight;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.Tint;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Carries out what modifiers make a bolt do besides flying and hitting ({@link Extra}). Numbers are ours. */
final class BoltExtras {

    private static final BoltParams BLAST = new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(2.0, true);
    private static final BoltParams GREAT_BLAST = new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(4.5, true);
    private static final BoltParams POP = new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(1.1, true);
    private static final BoltParams BUBBLE = new BoltParams(0.5, 30, 4.0, 0.0, 0, "bubble").bounce(3);
    static final BoltParams ZAP = new BoltParams(1.4, 7, 6.0, 0.0, 0, "spark");
    private static final BoltParams RAY = new BoltParams(2.0, 3, 5.0, 0.0, 0, "ray").flight(Flight::atOnce);
    private static final BoltParams BEAMS = new BoltParams(0.0, 14, 0.0, 0.0, 0, "ray").area(Area.Kind.EMIT, 0.0, 3, 0.0)
            .shards(2, new BoltParams(2.0, 5, 6.0, 0.0, 0, "ray").flight(Flight::atOnce)).flight(Flight::ghostly);
    /** Ticks a charmed creature stays on the players' side. */
    private static final int CHARMED = 1200;
    /** Ticks within which a creature has to die of a hit to rise again. */
    private static final int HAUNTED = 67;
    private static final BoltParams FIRE = new BoltParams(0.7, 16, 2.0, 0.0, 3, "flame").explode(0.9, false);
    private static final BoltParams DART = new BoltParams(0.5, 80, 6.0, 0.02, 0, "star").explode(1.0, true);
    private static final BoltParams BOMBLET = new BoltParams(0.45, 50, 3.0, 0.04, 0, "bomb").bounce(3).explode(1.0, true);

    private static final BoltParams VOID = new BoltParams(0.0, 30, 0.0, 0.0, 0, "void").area(Area.Kind.PULL, 7.0, 2, 0.14)
            .flight(Flight::ghostly);
    private static final BoltParams DISC = new BoltParams(0.0, 1200, 9.0, 0.0, 0, "disc");
    private static final BoltParams FIREBALL = new BoltParams(0.0, 1200, 4.0, 0.0, 4, "flame").explode(1.1, true);
    private static final BoltParams BOMB = new BoltParams(0.0, 1200, 0.0, 0.0, 0, "bomb").explode(3.4, true);
    /** What clings to a creature: nothing by itself, or a pull. */
    private static final BoltParams CLINGING = new BoltParams(0.0, 200, 0.0, 0.0, 0, "flame").flight(Flight::ghostly);
    private static final BoltParams CLINGING_PULL = new BoltParams(0.0, 200, 0.0, 0.0, 0, "void")
            .area(Area.Kind.PULL, 6.0, 2, 0.35).flight(Flight::ghostly);

    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);
    /** Ticks between two things thrown or copied, and for how long copies are made. */
    private static final int EVERY = 3;
    private static final int COPYING_TICKS = 100;
    private static final int BEHIND_EVERY = 2;
    private static final int BEHIND_TICKS = 66;
    private static final double BEHIND_SPEED = 0.01;
    /** For copies that circle: their own time would be up too soon. */
    private static final int LONG = 1200;
    /** Most bolts one bolt can bring forth. */
    private static final int MOST = 60;
    private static final double SLOW = 0.15;
    private static final int STING_EVERY = 4;
    private static final double STING_RANGE = 2.0;
    private static final float STING = 1.5f;
    private static final double DEVOUR_RANGE = 16.0;
    private static final double JUMP_RANGE = 3.0;
    private static final double SEND_AWAY_RANGE = 12.0;
    private static final int SPOKES_EVERY = 4;
    private static final double SPOKES_TURN = 0.08;
    private static final double CROWD_RANGE = 16.0;
    private static final double CROWD_MOST = 40.0;
    private static final long CROWD_RESTS = 40;
    private static final Map<LivingEntity, Long> COUNTED = new WeakHashMap<>();
    private static final double SHIELD_RADIUS = 1.4;
    private static final double SHIELD_SEES = 4.0;
    private static final double SHIELD_COS = 0.7;
    private static final int SHIELD_HOLDS = 5;
    private static final double PETRIFIES_BELOW = 0.4;
    private static final double CRUMBLES = 3.5;
    private static final double MISFIRES = 0.1;
    private static final double ORBIT_RADIUS = 1.6;
    /** Radians a tick. */
    private static final double ORBIT_TURN = 0.3;

    private final List<Extra> extras;
    private final Mods childMods;
    private final MatterExtras matter = new MatterExtras();
    /** Which one of a {@link Extra#CHAIN} this is. */
    private int link = 1;
    private int made;
    /** Shots its shield has turned away. */
    private int turnedAway;
    /** The creature this clings to and what it does there, or null. */
    private LivingEntity host;
    private Extra clinging;

    BoltExtras(Mods mods) {
        this.extras = mods.extras();
        this.childMods = mods.harmless() ? Mods.NONE.withoutDamage() : Mods.NONE;
    }

    /** Once a tick. Returns true if the bolt has fallen apart and is no more. */
    boolean fly(Bolt self, ServerLevel level, Entity caster, int age, List<Bolt> out) {
        for (Extra extra : extras) {
            matter.fly(extra, self, level, caster, age, out);
        }
        for (Extra extra : extras) {
            Vec3 way = self.way();
            boolean turn = age % EVERY == 0;
            boolean copying = turn && age <= COPYING_TICKS;
            switch (extra) {
                case THROW_FIRE -> throwIf(turn, self, FIRE, anywhere(), out);
                case THROW_ZAPS -> throwIf(turn, self, ZAP, anywhere(), out);
                case THROW_FIRE_SIDEWAYS -> {
                    Vec3 side = side(way);
                    throwIf(turn, self, FIRE, side, out);
                    throwIf(turn, self, FIRE, side.scale(-1.0), out);
                }
                case COPIES_ANYWHERE -> throwIf(copying, self, self.params(), anywhere(), out);
                case COPIES_DOWN -> throwIf(copying, self, self.params(), DOWN, out);
                case COPIES_UP -> throwIf(copying, self, self.params(), DOWN.scale(-1.0), out);
                case COPIES_BEHIND -> {
                    if (age % BEHIND_EVERY == 0 && age <= BEHIND_TICKS) {
                        launch(self, self.params(), self.pos(), anywhere().scale(BEHIND_SPEED), out);
                    }
                }
                case STING -> {
                    if (age % STING_EVERY == 0 && !childMods.harmless()) {
                        sting(self, level, caster);
                    }
                }
                case DEVOUR -> {
                    if (age == 1) {
                        self.strengthen(CastManager.devour(self, DEVOUR_RANGE));
                    }
                }
                case JUMP -> self.jump(caster, JUMP_RANGE);
                case MISFIRE -> {
                    if (age == 1 && ThreadLocalRandom.current().nextDouble() < MISFIRES) {
                        level.sendParticles(ParticleTypes.SMOKE, self.pos().x, self.pos().y, self.pos().z, 10, 0.1, 0.1,
                                0.1, 0.03);
                        return true;
                    }
                }
                case THROW_VINES -> throwIf(turn, self, Spells.LASHING_VINE.bolt(), anywhere(), out);
                case LIGHT -> Glow.at(self, level, self.pos(), 15);
                case THROW_RAYS -> throwIf(turn, self, RAY, anywhere(), out);
                case ORBIT_RAYS -> {
                    if (age % SPOKES_EVERY == 0) {
                        Vec3 spoke = new Vec3(Math.cos(age * SPOKES_TURN), 0.0, Math.sin(age * SPOKES_TURN));
                        for (int i = 0; i < 4; i++) {
                            throwIf(true, self, RAY, spoke, out);
                            spoke = new Vec3(-spoke.z, 0.0, spoke.x);
                        }
                    }
                }
                case CROWD_POWER -> {
                    if (age == 1) {
                        self.strengthen(crowd(self, level, caster));
                    }
                }
                case SHIELD -> shield(self, level, way);
                case RAINBOW_TRAIL -> {
                    for (Tint colour : Tint.values()) {
                        if (colour.ordinal() < Tint.RAINBOW.ordinal()) {
                            Vec3 at = self.pos().add(0.0, 0.3 - 0.12 * colour.ordinal(), 0.0);
                            level.sendParticles(BoltLook.coloured(colour.rgb(0)), at.x, at.y, at.z, 2, 0.1, 0.02, 0.1, 0.0);
                        }
                    }
                }
                case ORBIT_DISCS -> orbit(age, self, DISC, out);
                case ORBIT_FIRE -> orbit(age, self, FIREBALL, out);
                case ORBIT_BOMBS -> orbit(age, self, BOMB, out);
                case ORBIT_COPIES -> orbit(age, self, self.params(), out);
                case SPLIT_OFF -> {
                    if (age == 1) {
                        for (float turnBy : new float[] {-0.13f, 0.13f}) {
                            launch(self, self.params(), self.pos(), self.vel().yRot(turnBy).scale(0.8), out);
                        }
                    }
                }
                case RAIN -> {
                    if (turn && self.vel().y < -0.05) {
                        for (int i = -2; i <= 2; i++) {
                            launch(self, DART, self.pos(), DOWN.add(side(way).scale(i * 0.35)).normalize()
                                    .scale(DART.speed()), out);
                        }
                        return true;
                    }
                }
                case STAR -> {
                    if (turn && self.vel().length() < SLOW) {
                        corners(self, DART, self.pos(), out);
                        return true;
                    }
                }
                default -> {
                    // at a bounce or at the end
                }
            }
        }
        return false;
    }

    /** A sixteenth of the health of every foe around, each counted once in 2 seconds. */
    private static double crowd(Bolt self, ServerLevel level, Entity caster) {
        long now = level.getGameTime();
        double power = 0.0;
        for (LivingEntity e : Areas.inside(level, self.pos(), CROWD_RANGE)) {
            if (e != caster && self.isFoe(e) && now - COUNTED.getOrDefault(e, -CROWD_RESTS) >= CROWD_RESTS) {
                COUNTED.put(e, now);
                power += Math.max(0.5, e.getMaxHealth() / 16.0);
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY(0.6), e.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
            }
        }
        return Math.min(CROWD_MOST, power);
    }

    /** Sends shots of the other side away that are within a quarter turn in front of it. */
    private void shield(Bolt self, ServerLevel level, Vec3 way) {
        for (int i = 0; i < 3; i++) {
            Vec3 p = self.pos().add(Bolt.withSpread(way, 90.0).scale(SHIELD_RADIUS));
            level.sendParticles(BoltLook.coloured(0x6AC8FF), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        turnedAway += Wards.turn(level, self.pos(), self.vel(), SHIELD_RADIUS, way, SHIELD_COS, SHIELD_HOLDS - turnedAway,
                CastManager.hostile(level, self.caster(), self.pos(), SHIELD_SEES));
    }

    /** It has just bounced and is on its new way. */
    void bounced(Bolt self, List<Bolt> out) {
        for (Extra extra : extras) {
            switch (extra) {
                case BOUNCE_BLAST -> launch(self, BLAST, self.pos(), Vec3.ZERO, out);
                case BOUNCE_POP -> launch(self, POP, self.pos(), Vec3.ZERO, out);
                case BOUNCE_BUBBLES -> {
                    for (int i = 0; i < 2; i++) {
                        launch(self, BUBBLE, self.pos(), Bolt.withSpread(self.way(), 150.0).scale(BUBBLE.speed()), out);
                    }
                }
                case BOUNCE_COPIES -> {
                    Vec3 side = side(self.way());
                    for (int i = 0; i < 4; i++) {
                        Vec3 way = self.way().scale(i < 2 ? 1.0 : -1.0).add(side.scale(i % 2 == 0 ? 1.0 : -1.0));
                        launch(self, self.params(), self.pos(), way.normalize().scale(self.params().speed()), out);
                    }
                }
                case BOUNCE_PULL -> launch(self, VOID, self.pos(), Vec3.ZERO, out);
                // Hardly moving: a beam points the way it flies.
                case BOUNCE_BEAMS -> launch(self, BEAMS, self.pos(), self.way().scale(0.001), out);
                case BOUNCE_RAY -> launch(self, Spells.LIGHT_RAY.bolt(), self.pos(),
                        self.way().scale(Spells.LIGHT_RAY.bolt().speed()), out);
                case BOUNCE_ZAP -> {
                    for (int i = 0; i < 3; i++) {
                        launch(self, ZAP, self.pos(), Bolt.withSpread(self.way(), 120.0).scale(ZAP.speed()), out);
                    }
                }
                default -> {
                    // not at a bounce
                }
            }
        }
    }

    /** It has just hit a creature. */
    void touched(Bolt self, ServerLevel level, LivingEntity who, List<Bolt> out) {
        for (Extra extra : extras) {
            matter.touched(extra, who);
            switch (extra) {
                case CLING_FIRE -> cling(self, who, extra, CLINGING, Extra.THROW_FIRE, out);
                case CLING_ZAPS -> cling(self, who, extra, CLINGING, Extra.THROW_ZAPS, out);
                case CLING_VINES -> cling(self, who, extra, CLINGING, Extra.THROW_VINES, out);
                case CLING_PULL -> cling(self, who, extra, CLINGING_PULL, null, out);
                case SEND_AWAY -> Areas.stray(level, who, SEND_AWAY_RANGE);
                case PETRIFY -> petrify(self, level, who);
                case CHARM -> {
                    if (self.caster() instanceof Player && Conditions.on(who, Condition.BLIGHTED)) {
                        Thralls.charm(who, CHARMED);
                    }
                }
                case RAISE -> {
                    if (self.caster() instanceof Player) {
                        Thralls.haunt(who, HAUNTED);
                    }
                }
                case OOZE_BLAST -> burstIf(Condition.OOZY, BLAST, self, who, out);
                case OOZE_BLAST_GREAT -> burstIf(Condition.OOZY, GREAT_BLAST, self, who, out);
                case SPIRIT_BLAST -> burstIf(Condition.TIPSY, BLAST, self, who, out);
                case SPIRIT_BLAST_GREAT -> burstIf(Condition.TIPSY, GREAT_BLAST, self, who, out);
                default -> {
                    // nothing to a creature
                }
            }
        }
    }

    /** A blast at a creature in this state. */
    private void burstIf(Condition state, BoltParams blast, Bolt self, LivingEntity who, List<Bolt> out) {
        if (Conditions.on(who, state)) {
            launch(self, blast, who.getBoundingBox().getCenter(), Vec3.ZERO, out);
        }
    }

    /** A blast here. */
    void burst(Bolt self, Vec3 at, List<Bolt> out) {
        launch(self, BLAST, at, Vec3.ZERO, out);
    }

    private static void petrify(Bolt self, ServerLevel level, LivingEntity who) {
        if (who.isAlive() && who.getHealth() <= who.getMaxHealth() * PETRIFIES_BELOW) {
            Entity caster = self.caster();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    who.getX(), who.getY(0.5), who.getZ(), 60, who.getBbWidth() / 2, who.getBbHeight() / 3,
                    who.getBbWidth() / 2, 0.05);
            // Much more than it has, whatever protects it.
            SpellDamage.hit(level, who, level.damageSources().indirectMagic(caster, caster), who.getMaxHealth() * 10);
        }
    }

    boolean clings(LivingEntity to, Extra kind) {
        return host == to && clinging == kind;
    }

    private void cling(Bolt self, LivingEntity who, Extra kind, BoltParams what, Extra does, List<Bolt> out) {
        if (!who.isAlive() || CastManager.clings(who, kind)
                || out.stream().anyMatch(b -> b.extras().clings(who, kind))) {
            return;
        }
        Bolt bolt = self.launch(what, who.getBoundingBox().getCenter(), Vec3.ZERO,
                does == null ? childMods : childMods.addExtra(does), out);
        if (bolt != null) {
            bolt.extras().host = who;
            bolt.extras().clinging = kind;
            bolt.tie(age -> who.isAlive() ? who.getBoundingBox().getCenter() : null);
        }
    }

    /** Four of these start to circle it in its first tick, level, one way round or the other. */
    private void orbit(int age, Bolt self, BoltParams what, List<Bolt> out) {
        if (age != 1) {
            return;
        }
        double turn = ThreadLocalRandom.current().nextBoolean() ? ORBIT_TURN : -ORBIT_TURN;
        for (int i = 0; i < 4; i++) {
            double start = Math.PI / 2 * i;
            Bolt bolt = self.launch(what, self.pos(), Vec3.ZERO, childMods.addLifetime(LONG), out);
            if (bolt != null) {
                bolt.tie(t -> self.stopped() ? null : self.pos().add(Math.cos(start + turn * t) * ORBIT_RADIUS, 0.0,
                        Math.sin(start + turn * t) * ORBIT_RADIUS));
            }
        }
    }

    /** Some spell with a blast, or one that stays in place. */
    private static BoltParams surprise() {
        List<BoltParams> all = Spells.all().stream().map(SpellDef::bolt).filter(b -> b != null
                && (b.explosion() > 0 || b.area() != Area.NONE)).toList();
        return all.get(ThreadLocalRandom.current().nextInt(all.size()));
    }

    /**
     * The bolt ends here.
     *
     * @param off away from the block it ended on, or null if it was something else
     */
    void ended(Bolt self, Vec3 at, Vec3 off, List<Bolt> out) {
        for (Extra extra : extras) {
            switch (extra) {
                case COPIES_AT_END -> corners(self, self.params(), at, out);
                case BOMBLETS -> corners(self, BOMBLET, at, out);
                case CRACKERS -> {
                    // One after another: each has a fuse a little longer than the last.
                    for (int i = 0; i < 6; i++) {
                        launch(self, new BoltParams(0.0, 2 + 3 * i, 0.0, 0.0, 0, "flame").explode(1.2, true)
                                .flight(Flight::ghostly), at.add(anywhere().scale(0.6)), Vec3.ZERO, out);
                    }
                }
                case CRUMBLE -> self.crumble(self.caster(), at, CRUMBLES);
                case SURPRISE -> {
                    Vec3 way = off != null ? off : self.way().scale(-1.0);
                    BoltParams what = surprise();
                    launch(self, what, at.add(way.scale(0.2)), way.scale(what.speed()), out);
                }
                case CHAIN -> {
                    if (link < Extra.CHAIN_LENGTH) {
                        // It goes on the same way; off a wall, or if it stood still, anywhere it can go.
                        Vec3 way = off != null ? Bolt.withSpread(off, 160.0)
                                : self.vel().length() < SLOW ? anywhere() : Bolt.withSpread(self.way(), 4.0);
                        Bolt next = self.launch(self.params(), at.add(way.scale(0.2)),
                                way.scale(self.params().speed()), childMods.addExtra(Extra.CHAIN), out);
                        if (next != null) {
                            next.extras().link = link + 1;
                        }
                    }
                }
                default -> {
                    // not at the end
                }
            }
        }
    }

    private void sting(Bolt self, ServerLevel level, Entity caster) {
        Vec3 at = self.pos();
        double r = STING_RANGE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, r * 2, r * 2, r * 2),
                e -> e.isAlive() && !(e instanceof Player) && !(e instanceof ArmorStand)
                        && e.getBoundingBox().distanceToSqr(at) <= r * r)) {
            SpellDamage.hit(level, e, level.damageSources().indirectMagic(caster, caster), STING);
        }
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 6, r * 0.4, r * 0.4, r * 0.4, 0.0);
    }

    private void throwIf(boolean now, Bolt self, BoltParams what, Vec3 way, List<Bolt> out) {
        if (now) {
            launch(self, what, self.pos().add(way.scale(0.2)), way.scale(what.speed()), out);
        }
    }

    /** Eight at once, toward the corners of a cube: evenly all round. */
    private void corners(Bolt self, BoltParams what, Vec3 at, List<Bolt> out) {
        for (int i = 0; i < 8; i++) {
            Vec3 way = new Vec3((i & 1) * 2 - 1, (i & 2) - 1, ((i & 4) >> 1) - 1).normalize();
            launch(self, what, at.add(way.scale(0.2)), way.scale(what.speed()), out);
        }
    }

    private void launch(Bolt self, BoltParams what, Vec3 at, Vec3 vel, List<Bolt> out) {
        Bolt bolt = made < MOST ? self.launch(what, at, vel, childMods, out) : null;
        if (bolt != null) {
            made++;
            if (host != null) {
                bolt.spare(host);
            }
        }
    }

    private static Vec3 anywhere() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double y = r.nextDouble(-1.0, 1.0);
        double turn = r.nextDouble(Math.PI * 2.0);
        double flat = Math.sqrt(1.0 - y * y);
        return new Vec3(Math.cos(turn) * flat, y, Math.sin(turn) * flat);
    }

    /** Level and square to the way; for one straight up or down, any level direction. */
    private static Vec3 side(Vec3 way) {
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        return side.lengthSqr() < 1.0e-6 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
    }
}
