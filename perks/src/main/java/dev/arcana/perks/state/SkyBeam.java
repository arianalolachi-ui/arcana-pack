package dev.arcana.perks.state;

import dev.arcana.perks.registry.PerkItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Skyfall Stone: a kick wakes it, and three seconds later a beam comes down on the place. It cuts a shaft down to
 * there and burns everyone in it, the one who kicked included. Bounded: a few layers of the shaft each tick.
 */
public final class SkyBeam {

    static final int WAIT = 60;
    static final int BURNS = 60;
    private static final double RADIUS = 3.5;
    private static final int HEIGHT = 72;
    private static final int LAYERS_PER_TICK = 5;
    private static final int HURT_TICKS = 4;
    /** In our points. The game's own damage counts five times on players (bestiary health rules). */
    private static final float DAMAGE = 60.0F;
    private static final float ON_PLAYERS = 0.2F;
    /** It goes through anything that can be dug, up to obsidian. */
    private static final float CUTS = 50.0F;
    private static final int MOST = 4;
    private static final DustParticleOptions GLOW = new DustParticleOptions(0xC79BFF, 2.0F);

    private static final class Beam {
        private final ServerLevel level;
        private final Vec3 at;
        private int age;

        private Beam(ServerLevel level, Vec3 at) {
            this.level = level;
            this.at = at;
        }
    }

    private static final List<Beam> BEAMS = new ArrayList<>();
    /** Thrown stones, and the ticks until they wake. */
    private static final Map<ItemEntity, Integer> FLYING = new HashMap<>();
    private static final int FLIGHT = 15;

    private SkyBeam() {
    }

    static void clear() {
        BEAMS.clear();
        FLYING.clear();
    }

    /** What the perk gives: the stone, lying still a step in front of the player. */
    static void give(ServerPlayer player) {
        layAhead(player, new ItemStack(PerkItems.SKYFALL_STONE), 0.0F);
    }

    /** Puts an item on the ground a step in front of the player, or at their feet if a wall is there. */
    static void layAhead(ServerPlayer player, ItemStack what, float turn) {
        ServerLevel level = player.level();
        Vec3 at = player.position().add(0.0, 0.3, 0.0);
        Vec3 ahead = at.add(Vec3.directionFromRotation(0.0F, player.getYRot() + turn));
        boolean free = level.noCollision(AABB.ofSize(ahead, 0.3, 0.3, 0.3));
        ItemEntity item = new ItemEntity(level, free ? ahead.x : at.x, at.y, free ? ahead.z : at.z, what);
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(20);
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
    }

    /** A kick reaches this far around {@code foot}: wakes the stones lying there. */
    public static boolean kick(ServerLevel level, Vec3 foot, double radius, Vec3 velocity) {
        boolean any = false;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(foot, radius * 2, radius * 2, radius * 2),
                e -> e.isAlive() && e.getItem().is(PerkItems.SKYFALL_STONE)
                        && e.getBoundingBox().distanceToSqr(foot) <= radius * radius)) {
            any |= wake(item);
        }
        return any;
    }

    /** Far Grasp has thrown something: a stone wakes in flight, so the beam falls where it is then. */
    static void thrown(ItemEntity item) {
        if (item.getItem().is(PerkItems.SKYFALL_STONE)) {
            FLYING.put(item, FLIGHT);
        }
    }

    static boolean wake(ItemEntity stone) {
        if (BEAMS.size() >= MOST || !(stone.level() instanceof ServerLevel level)) {
            return false;
        }
        BEAMS.add(new Beam(level, stone.position()));
        stone.getItem().shrink(1);
        if (stone.getItem().isEmpty()) {
            stone.discard();
        }
        level.playSound(null, stone.getX(), stone.getY(), stone.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS,
                3.0F, 0.6F);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(stone) < 40.0 * 40.0) {
                player.sendOverlayMessage(Component.literal("The stone calls the sky down. Get away from it!"));
            }
        }
        return true;
    }

    public static int beams() {
        return BEAMS.size();
    }

    public static void tick() {
        FLYING.replaceAll((stone, left) -> left - 1);
        FLYING.entrySet().removeIf(e -> e.getKey().isRemoved() || e.getValue() <= 0 && woken(e.getKey()));
        BEAMS.removeIf(beam -> {
            burn(beam);
            return ++beam.age > WAIT + BURNS;
        });
    }

    private static boolean woken(ItemEntity stone) {
        wake(stone);
        return true;
    }

    private static void burn(Beam beam) {
        ServerLevel level = beam.level;
        Vec3 at = beam.at;
        if (beam.age < WAIT) {
            // A thin thread of light that thickens.
            double width = 0.05 + 0.4 * beam.age / WAIT;
            for (int up = 0; up < 24; up += 2) {
                level.sendParticles(GLOW, true, false, at.x, at.y + up, at.z, 2, width, 1.0, width, 0.0);
            }
            return;
        }
        if (beam.age == WAIT) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 4.0F, 0.7F);
        }
        int top = HEIGHT - (beam.age - WAIT) * LAYERS_PER_TICK;
        BlockPos middle = BlockPos.containing(at);
        for (int up = top; up > top - LAYERS_PER_TICK && up >= -1; up--) {
            cut(level, middle.above(up));
        }
        if (top > LAYERS_PER_TICK) {
            return; // still on its way down
        }
        for (int up = 0; up < 24; up += 3) {
            level.sendParticles(ParticleTypes.END_ROD, true, false, at.x, at.y + up, at.z, 10, RADIUS / 2, 1.5, RADIUS / 2, 0.0);
            level.sendParticles(GLOW, true, false, at.x, at.y + up, at.z, 14, RADIUS / 2, 1.5, RADIUS / 2, 0.0);
        }
        if (beam.age % HURT_TICKS == 0) {
            AABB shaft = new AABB(at.x - RADIUS, at.y - 1.0, at.z - RADIUS, at.x + RADIUS, at.y + HEIGHT, at.z + RADIUS);
            for (Entity e : level.getEntities((Entity) null, shaft, e -> e instanceof LivingEntity && e.isAlive())) {
                double dx = e.getX() - at.x;
                double dz = e.getZ() - at.z;
                if (dx * dx + dz * dz <= RADIUS * RADIUS) {
                    e.hurtServer(level, level.damageSources().magic(), e instanceof Player ? DAMAGE * ON_PLAYERS : DAMAGE);
                }
            }
        }
    }

    private static void cut(ServerLevel level, BlockPos middle) {
        int r = (int) Math.ceil(RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, 0, -r), middle.offset(r, 0, r))) {
            BlockState state = level.getBlockState(pos);
            float hardness = state.getDestroySpeed(level, pos);
            if (pos.distSqr(middle) <= RADIUS * RADIUS && !state.isAir() && !state.hasBlockEntity() && hardness >= 0.0F
                    && hardness <= CUTS) {
                level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
