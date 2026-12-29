package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.EnemyShot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a blob or an ember leaves where it ends: a splash, and a bit of what it was made of. */
final class Spill {

    /** Where the first few cells go, seen from where it ended. */
    private static final int[][] PLACES = {{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};

    private Spill() {
    }

    static void at(ServerLevel level, Vec3 pos, EnemyShot kind, Entity shooter, LivingEntity struck) {
        EnemyShot.Splash splash = kind.splash();
        if (splash.radius() > 0.0) {
            for (Entity e : level.getEntities(shooter, new AABB(pos, pos).inflate(splash.radius()),
                    e -> e instanceof LivingEntity && e != struck && e.isAlive() && !e.isSpectator()
                            && !(shooter instanceof Player && e instanceof Player))) {
                double damage = kind.splashDamage(Math.sqrt(e.getBoundingBox().distanceToSqr(pos)));
                if (damage > 0.0) {
                    e.hurtServer(level, EnemyDamage.hit(level, shooter, kind), (float) damage);
                }
            }
        }
        boolean fire = kind == EnemyShot.EMBER;
        ParticleOptions bits = fire ? ParticleTypes.FLAME
                : new DustParticleOptions(kind == EnemyShot.ACID ? 0xB8E03A : 0x4FBF5A, 1.1f);
        level.sendParticles(bits, pos.x, pos.y, pos.z, fire ? 8 : 18, 0.18, 0.18, 0.18, 0.04);
        level.playSound(null, pos.x, pos.y, pos.z, fire ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.SLIME_SQUISH_SMALL,
                SoundSource.HOSTILE, 0.5f, fire ? 1.7f : 0.8f);
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            leave(level, BlockPos.containing(pos), splash, fire);
        }
    }

    /** Only air gives way. Without the materials mod there is no sludge or acid, and nothing is left. */
    private static void leave(ServerLevel level, BlockPos at, EnemyShot.Splash splash, boolean fire) {
        BlockState material = fire ? null : BuiltInRegistries.BLOCK
                .getOptional(Identifier.fromNamespaceAndPath("arcana_materials", splash.material()))
                .map(b -> b.defaultBlockState()).orElse(null);
        if (material == null && !fire) {
            return;
        }
        int left = splash.cells();
        for (int[] place : PLACES) {
            BlockPos p = at.offset(place[0], place[1], place[2]);
            if (left == 0) {
                return;
            }
            if (!level.getBlockState(p).isAir()) {
                continue;
            }
            BlockState state = fire ? BaseFireBlock.getState(level, p) : material;
            if (state.canSurvive(level, p)) {
                level.setBlockAndUpdate(p, state);
                left--;
            }
        }
    }
}
