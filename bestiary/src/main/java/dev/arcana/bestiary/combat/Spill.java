package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.Herd;
import net.fabricmc.loader.api.FabricLoader;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What a blob or an ember leaves where it ends: a splash, and a bit of what it was made of. */
final class Spill {

    /** Where its cells go, seen from where it ended: a ball of blocks, nearest first and the lower of two first. */
    private static final int[][] PLACES = ball();

    private static final Logger LOGGER = LoggerFactory.getLogger("arcana_bestiary");
    /** Names already complained about. */
    private static final Set<String> MISSING = new HashSet<>();

    private Spill() {
    }

    private static int[][] ball() {
        List<int[]> places = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x * x + y * y + z * z <= 5) {
                        places.add(new int[] {x, y, z});
                    }
                }
            }
        }
        places.sort(Comparator.<int[]>comparingInt(p -> p[0] * p[0] + p[1] * p[1] + p[2] * p[2]).thenComparingInt(p -> p[1]));
        return places.toArray(int[][]::new);
    }

    static void at(ServerLevel level, Vec3 pos, EnemyShot kind, Entity shooter, LivingEntity struck) {
        EnemyShot.Splash splash = kind.splash();
        if (splash.material().equals(EnemyShot.ANY_BREW)) {
            String brew = EnemyShot.BREWS.get(level.getRandom().nextInt(EnemyShot.BREWS.size()));
            splash = new EnemyShot.Splash(brew, splash.cells(), splash.damage(), splash.radius());
        }
        if (splash.radius() > 0.0) {
            for (Entity e : level.getEntities(shooter, new AABB(pos, pos).inflate(splash.radius()),
                    e -> e instanceof LivingEntity && e != struck && e.isAlive() && !e.isSpectator()
                            && !(isFriendly(shooter) && isFriendly(e)))) {
                double damage = kind.splashDamage(Math.sqrt(e.getBoundingBox().distanceToSqr(pos)));
                if (damage > 0.0) {
                    e.hurtServer(level, EnemyDamage.hit(level, shooter, kind), (float) damage);
                }
            }
        }
        boolean fire = splash.material().equals("fire");
        ParticleOptions bits = fire ? ParticleTypes.FLAME
                : new DustParticleOptions(colour(splash.material()), 1.1f);
        double spread = splash.cells() > 6 ? 0.8 : 0.18;
        level.sendParticles(bits, pos.x, pos.y, pos.z, fire ? 8 : 15 + splash.cells() * 3, spread, spread, spread, 0.04);
        level.playSound(null, pos.x, pos.y, pos.z, fire ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.SLIME_SQUISH_SMALL,
                SoundSource.HOSTILE, 0.5f, fire ? 1.7f : 0.8f);
        if (level.getGameRules().get(GameRules.MOB_GRIEFING) && !(isFriendly(shooter) && !(shooter instanceof Player))) {
            leave(level, BlockPos.containing(pos), splash, fire);
        }
    }

    private static int colour(String material) {
        return switch (material) {
            case "acid" -> 0xB8E03A;
            case "blight_sludge" -> 0x4FBF5A;
            default -> BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("arcana_materials", material))
                    .map(b -> b.defaultMapColor().col).orElse(0xC8D8E0);
        };
    }

    /** Players and whoever fights for them: they don't splash each other, and friends leave no mess behind. */
    private static boolean isFriendly(Entity e) {
        return e instanceof Player || Shots.herdOf(e) == Herd.FRIENDS;
    }

    /** Only air gives way. Without the materials mod there is no sludge or acid, and nothing is left. */
    private static void leave(ServerLevel level, BlockPos at, EnemyShot.Splash splash, boolean fire) {
        BlockState material = fire ? null : BuiltInRegistries.BLOCK
                .getOptional(Identifier.fromNamespaceAndPath("arcana_materials", splash.material()))
                .map(b -> b.defaultBlockState()).orElse(null);
        if (material == null && !fire) {
            if (FabricLoader.getInstance().isModLoaded("arcana_materials") && MISSING.add(splash.material())) {
                LOGGER.warn("The materials mod has no block called {}: enemies leave nothing there", splash.material());
            }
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
