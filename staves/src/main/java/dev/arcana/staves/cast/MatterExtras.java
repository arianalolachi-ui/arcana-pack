package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Curse;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Matter;
import dev.arcana.staves.network.SparkArcPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/** The part of {@link BoltExtras} that has to do with materials, and the lines between bolts. Numbers are ours. */
final class MatterExtras {

    /** @param chance of a block each tick; @param covers what it leaves on a creature it hits, or null */
    private record Trail(String block, double chance, Condition covers) {
    }

    private record Change(Predicate<BlockState> from, String to) {
    }

    private static final Map<Extra, Trail> TRAILS = Map.of(
            Extra.TRAIL_WATER, new Trail("flowing_water", 0.6, Condition.WET),
            Extra.TRAIL_OIL, new Trail("oil", 0.6, Condition.OILY),
            Extra.TRAIL_ACID, new Trail("acid", 0.2, null),
            Extra.TRAIL_SLUDGE, new Trail("blight_sludge", 0.3, Condition.BLIGHTED),
            Extra.TRAIL_POWDER, new Trail("black_powder", 0.6, null));
    private static final Map<Extra, Change> CHANGES = Map.of(
            Extra.WATER_TO_SLUDGE, new Change(Matters.named(Set.of("flowing_water")), "blight_sludge"),
            Extra.BLOOD_TO_ACID, new Change(Matters.named(Set.of("blood")), "acid"),
            Extra.MOLTEN_TO_BLOOD, new Change(Matters.named(Set.of("molten_rock")), "blood"),
            Extra.SLUDGE_TO_ACID, new Change(Matters.named(Set.of("blight_sludge")), "acid"));
    /** What a {@link Extra#STRANGE_CHANGE} can turn things into. */
    private static final List<String> STRANGE = List.of("flowing_water", "oil", "molten_rock", "acid", "blight_sludge",
            "ooze", "loose_sand", "blood", "black_powder");
    private static final Matter SAND = new Matter("loose_sand", Matter.How.TURN, 0.0, 2.2, 1);

    private static final int CHANGE_EVERY = 2;
    private static final double CHANGE_RADIUS = 3.0;
    private static final int CHANGE_MOST = 24;
    private static final int BLASTS_EVERY = 4;
    private static final int BLAST_TAKES = 6;
    private static final int EATS_TICKS = 66;
    private static final int LINE_TICKS = 40;
    private static final double LINE_RANGE = 8.0;
    private static final float LINE_FIRE_HURTS = 1.0f;
    private static final float LINE_SPARKS_HURT = 3.0f;

    /** What this bolt's strange change makes. */
    private String strange;

    void fly(Extra extra, Bolt self, ServerLevel level, Entity caster, int age, List<Bolt> out) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Trail trail = TRAILS.get(extra);
        if (trail != null && r.nextDouble() < trail.chance()) {
            Matters.leave(level, caster, self.pos(), trail.block());
        }
        Change change = CHANGES.get(extra);
        if (change != null && age % CHANGE_EVERY == 0) {
            Matters.change(level, caster, self.pos(), CHANGE_RADIUS, change.from(), change.to(), CHANGE_MOST);
        }
        switch (extra) {
            case STRANGE_CHANGE -> {
                if (strange == null) {
                    strange = STRANGE.get(r.nextInt(STRANGE.size()));
                }
                if (age % CHANGE_EVERY == 0) {
                    Matters.change(level, caster, self.pos(), CHANGE_RADIUS, Matters.LIQUIDS, strange, CHANGE_MOST);
                    Matters.change(level, caster, self.pos(), CHANGE_RADIUS, Matters.POWDERS, strange, CHANGE_MOST);
                }
            }
            case LIQUID_TO_BLASTS -> {
                if (age % BLASTS_EVERY == 0 && Matters.change(level, caster, self.pos(), CHANGE_RADIUS, Matters.LIQUIDS,
                        null, BLAST_TAKES) > 0) {
                    self.extras().burst(self, self.pos(), out);
                }
            }
            case GROUND_TO_SAND -> {
                if (age % CHANGE_EVERY == 0) {
                    Matters.end(level, caster, self.pos(), SAND, List.of());
                }
            }
            case EAT_GROUND -> {
                if (age <= EATS_TICKS) {
                    self.eat(caster, 1.3);
                }
            }
            case LINE_FIRE, LINE_SPARKS, LINE_POWDER, LINE_SLUDGE -> {
                if (age <= LINE_TICKS) {
                    CastManager.partners(self, extra, LINE_RANGE).forEach(other -> line(extra, self, level, caster, age,
                            self.pos(), other.pos()));
                }
            }
            default -> {
                // not about materials, or not in flight
            }
        }
    }

    void touched(Extra extra, LivingEntity who) {
        Trail trail = TRAILS.get(extra);
        if (trail != null && trail.covers() != null) {
            Conditions.cover(who, trail.covers());
        }
    }

    private static void line(Extra kind, Bolt self, ServerLevel level, Entity caster, int age, Vec3 a, Vec3 b) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 somewhere = a.lerp(b, r.nextDouble());
        switch (kind) {
            case LINE_FIRE -> {
                int flames = (int) Math.ceil(a.distanceTo(b));
                for (int i = 0; i < flames; i++) {
                    Vec3 p = a.lerp(b, r.nextDouble());
                    level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
                }
                if (age % 4 == 0) {
                    for (LivingEntity e : between(self, level, caster, a, b)) {
                        SpellDamage.hit(level, e, level.damageSources().indirectMagic(caster, caster), LINE_FIRE_HURTS);
                        e.igniteForSeconds(3);
                    }
                }
            }
            case LINE_SPARKS -> {
                if (age % 4 == 0) {
                    SparkArcPayload.send(level, a, b, false);
                    for (LivingEntity e : between(self, level, caster, a, b)) {
                        SpellDamage.hit(level, e, level.damageSources().indirectMagic(caster, caster),
                                (float) (LINE_SPARKS_HURT * Curses.more(e, Curse.SPARKS)));
                    }
                }
            }
            case LINE_POWDER -> Matters.leave(level, caster, somewhere, "black_powder");
            default -> {
                if (age % 2 == 0) {
                    Matters.leave(level, caster, somewhere, "blight_sludge");
                }
            }
        }
    }

    /** Who stands in the way of a line. */
    private static List<LivingEntity> between(Bolt self, ServerLevel level, Entity caster, Vec3 a, Vec3 b) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(0.5), e -> e != caster && self.isFoe(e)
                && (e.getBoundingBox().inflate(0.2).contains(a) || e.getBoundingBox().inflate(0.2).clip(a, b).isPresent()));
    }
}
