package dev.arcana.staves.cast;

import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The spell that ends everything: fourteen scenes of 5 seconds around its caster, each worse than the one before, but
 * for the last one. Everything in it is some spell's projectile and counts against the cap on bolts.
 */
final class Finale {

    static final int SCENE = 100;
    private static final int EVERY = 10;
    private static final double NEAR = 5.0;
    private static final double FAR = 16.0;
    private static final double SEES = 32.0;
    private static final int DEEPEST = 3;

    private Finale() {
    }

    static void tick(Bolt self, ServerLevel level, Entity caster, int age, List<Bolt> out) {
        int scene = (age - 1) / SCENE + 1;
        int since = (age - 1) % SCENE;
        Vec3 at = caster.getBoundingBox().getCenter();
        if (since == 0) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 3.0f,
                    0.5f + 0.06f * scene);
            once(scene, self, level, caster, at, out);
        }
        if (since % EVERY == 0) {
            again(scene, self, level, at, somewhere(at), out);
        }
    }

    private static void once(int scene, Bolt self, ServerLevel level, Entity caster, Vec3 at, List<Bolt> out) {
        Vec3 above = at.add(0.0, 7.0, 0.0);
        switch (scene) {
            case 1 -> self.dig(caster, at.add(0.0, -4.0, 0.0), 4.5, false);
            case 2 -> put(self, Spells.SEA_OF_LAVA.bolt(), above, Vec3.ZERO, out);
            case 5 -> put(self, Spells.SEA_OF_ACID.bolt(), above, Vec3.ZERO, out);
            case 6 -> put(self, Spells.FALLING_SKY.bolt(), at, Vec3.ZERO, out);
            // What is left of the enemies is as good as new.
            case 10 -> Areas.inside(level, at, SEES).stream().filter(e -> e != caster && self.isFoe(e)).forEach(e -> {
                e.setHealth(e.getMaxHealth());
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, e.getX(), e.getY(0.5), e.getZ(), 30, 0.3, 0.5, 0.3, 0.3);
            });
            case 14 -> level.addFreshEntity(new ItemEntity(level, at.x, at.y + 1.0, at.z,
                    StaffStack.found(level.getRandom().nextLong(), DEEPEST, true)));
            default -> {
                // it goes on and on instead
            }
        }
    }

    private static void again(int scene, Bolt self, ServerLevel level, Vec3 at, Vec3 spot, List<Bolt> out) {
        switch (scene) {
            case 3 -> put(self, Spells.POWDER_CRATE.bolt(), spot, Vec3.ZERO, out);
            case 4 -> ring(self, Spells.LIGHT_RAY.bolt(), spot, 16, out);
            case 7 -> ring(self, Spells.STORM_BALL.bolt(), spot, 4, out);
            case 8 -> ring(self, Spells.COMET_DART.bolt(), spot, 8, out);
            case 9 -> put(self, Spells.HAMMER_BOLT.bolt(), spot, at.subtract(spot).normalize(), out);
            case 11 -> put(self, Spells.BURROWER.bolt(), spot, at.subtract(spot).normalize(), out);
            case 12 -> Purse.drop(level, spot, 200);
            case 13 -> ring(self, Spells.CATACLYSM.bolt(), spot, 4, out);
            default -> {
                // once was enough
            }
        }
    }

    /** All round, level. */
    private static void ring(Bolt self, BoltParams what, Vec3 at, int n, List<Bolt> out) {
        for (int i = 0; i < n; i++) {
            double turn = Math.PI * 2 * i / n;
            put(self, what, at, new Vec3(Math.cos(turn), 0.0, Math.sin(turn)), out);
        }
    }

    private static void put(Bolt self, BoltParams what, Vec3 at, Vec3 way, List<Bolt> out) {
        self.launch(what, at, way.scale(what.speed()), Mods.NONE, out);
    }

    /** Around the caster, hardly ever below them. */
    private static Vec3 somewhere(Vec3 at) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double turn = r.nextDouble(Math.PI * 2);
        double far = r.nextDouble(NEAR, FAR);
        return at.add(Math.cos(turn) * far, r.nextDouble(-1.0, 8.0), Math.sin(turn) * far);
    }
}
