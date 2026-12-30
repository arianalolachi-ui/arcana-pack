package dev.arcana.staves.cast;

import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Carries out what modifiers make a bolt do besides flying and hitting ({@link Extra}). Numbers are ours. */
final class BoltExtras {

    private static final BoltParams BLAST = new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(2.0, true);
    private static final BoltParams POP = new BoltParams(0.0, 1, 0.0, 0.0, 0, "flame").explode(1.1, true);
    private static final BoltParams BUBBLE = new BoltParams(0.5, 30, 4.0, 0.0, 0, "bubble").bounce(3);
    private static final BoltParams ZAP = new BoltParams(1.4, 7, 6.0, 0.0, 0, "spark");
    private static final BoltParams FIRE = new BoltParams(0.7, 16, 2.0, 0.0, 3, "flame").explode(0.9, false);
    private static final BoltParams DART = new BoltParams(0.5, 80, 6.0, 0.02, 0, "star").explode(1.0, true);
    private static final BoltParams BOMBLET = new BoltParams(0.45, 50, 3.0, 0.04, 0, "bomb").bounce(3).explode(1.0, true);

    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);
    /** Ticks between two things thrown or copied, and for how long copies are made. */
    private static final int EVERY = 3;
    private static final int COPYING_TICKS = 100;
    private static final int BEHIND_EVERY = 2;
    private static final int BEHIND_TICKS = 66;
    private static final double BEHIND_SPEED = 0.01;
    /** Most bolts one bolt can bring forth. */
    private static final int MOST = 60;
    private static final double SLOW = 0.15;
    private static final int STING_EVERY = 4;
    private static final double STING_RANGE = 2.0;
    private static final float STING = 1.5f;
    private static final double DEVOUR_RANGE = 16.0;

    private final List<Extra> extras;
    private final Mods childMods;
    /** Which one of a {@link Extra#CHAIN} this is. */
    private int link = 1;
    private int made;

    BoltExtras(Mods mods) {
        this.extras = mods.extras();
        this.childMods = mods.harmless() ? Mods.NONE.withoutDamage() : Mods.NONE;
    }

    /** Once a tick. Returns true if the bolt has fallen apart and is no more. */
    boolean fly(Bolt self, ServerLevel level, Entity caster, int age, List<Bolt> out) {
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
            e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), STING);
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
        if (made < MOST && self.launch(what, at, vel, childMods, out) != null) {
            made++;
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
