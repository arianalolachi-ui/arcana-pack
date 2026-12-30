package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.Herd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What a Hexer's curse leaves: a small cloud that follows someone and rains on them. It does no harm by itself; it puts them
 * out, wets them and what they stand on, and shows everyone where they are.
 */
public final class RainClouds {

    private static final int DROP_EVERY = 10;

    /** Ticks each cloud still has. */
    private static final Map<LivingEntity, Integer> CLOUDS = new HashMap<>();

    private RainClouds() {
    }

    static void over(LivingEntity target, int ticks) {
        if (target.isAlive()) {
            CLOUDS.merge(target, ticks, Math::max);
        }
    }

    /** Ticks left of the one over this head, 0 = none. */
    public static int left(LivingEntity target) {
        return CLOUDS.getOrDefault(target, 0);
    }

    static void clear() {
        CLOUDS.clear();
    }

    static void tick() {
        for (Iterator<Map.Entry<LivingEntity, Integer>> it = CLOUDS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Integer> cloud = it.next();
            LivingEntity under = cloud.getKey();
            int left = cloud.getValue() - 1;
            if (left <= 0 || !under.isAlive() || under.isRemoved() || !(under.level() instanceof ServerLevel level)) {
                it.remove();
                continue;
            }
            cloud.setValue(left);
            rain(level, under, left);
        }
    }

    private static void rain(ServerLevel level, LivingEntity under, int left) {
        double top = under.getY() + under.getBbHeight() + 1.1;
        if (left % 4 == 0) {
            level.sendParticles(ParticleTypes.CLOUD, under.getX(), top, under.getZ(), 5, 0.4, 0.05, 0.4, 0.0);
            level.sendParticles(ParticleTypes.FALLING_WATER, under.getX(), top - 0.15, under.getZ(), 4, 0.3, 0.0, 0.3, 0.0);
        }
        if (left % DROP_EVERY == 0) {
            under.clearFire();
            if (level.getGameRules().get(GameRules.MOB_GRIEFING) && Shots.herdOf(under) != Herd.FRIENDS) {
                drop(level, under.blockPosition());
            }
        }
    }

    /** An eighth of a block of the materials mod's water, if that mod is there. */
    private static void drop(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at).isAir()) {
            return;
        }
        BlockState water = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("arcana_materials", "flowing_water"))
                .map(b -> b.defaultBlockState()).orElse(null);
        if (water == null) {
            return;
        }
        for (Property<?> p : water.getProperties()) {
            if (p instanceof IntegerProperty fill && p.getName().equals("fill")) {
                water = water.setValue(fill, 1);
            }
        }
        level.setBlockAndUpdate(at, water);
    }
}
