package dev.arcana.staves.cast;

import dev.arcana.staves.network.ShakePayload;
import dev.arcana.staves.registry.ModParticles;
import dev.arcana.staves.rules.Shake;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Blasts too large for one tick. Each grows by up to a block of radius a tick, and all of them together look at no more
 * than {@link #LOOKS} blocks a tick, so a second one makes both slower rather than the game. One can also just open the
 * ground, and hurt nobody.
 */
final class HugeBlasts {

    private static final int LOOKS = 6000;
    /** More at once than this would only wait for each other. */
    private static final int MOST = 4;
    /** Our points at the middle; a third of it at the edge. */
    private static final double DAMAGE = 260.0;
    /** What holds even against these: obsidian, bedrock and the like. Not hard rock: Noita's two giants go through it as well. */
    private static final float HOLDS = 100.0F;

    /** The front of the blast. */
    private static final ParticleOptions FRONT = ModParticles.glow(0xFFB040, 0.6f);

    private static final List<Blast> BLASTS = new ArrayList<>();

    private HugeBlasts() {
    }

    private static final class Blast {
        final ServerLevel level;
        final UUID caster;
        final Vec3 at;
        final double radius;
        final double strength;
        /** Only the ground goes. */
        final boolean quiet;
        final Set<UUID> hit = new HashSet<>();
        /** The shell it is working on, and how far it has come there. */
        int shell;
        int x;
        int y;
        int z;

        Blast(ServerLevel level, UUID caster, Vec3 at, double radius, double strength, boolean quiet) {
            this.level = level;
            this.caster = caster;
            this.at = at;
            this.radius = radius;
            this.strength = strength;
            this.quiet = quiet;
        }
    }

    static void start(ServerLevel level, Entity caster, Vec3 at, double radius, double strength) {
        if (BLASTS.size() < MOST) {
            BLASTS.add(new Blast(level, caster.getUUID(), at, radius, strength, false));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 6.0F, 0.5F);
            // Not an explosion of the game, so it has to say so itself.
            for (ServerPlayer player : level.players()) {
                ShakePayload.send(player, Shake.ofBlast(radius, Math.max(0.0, player.position().distanceTo(at) - radius)));
            }
        }
    }

    /** All the ground within {@code radius} is gone, without a blast. */
    static void open(ServerLevel level, Entity caster, Vec3 at, double radius) {
        if (BLASTS.size() < MOST) {
            BLASTS.add(new Blast(level, caster.getUUID(), at, radius, 0.0, true));
        }
    }

    static int count() {
        return BLASTS.size();
    }

    static void clear() {
        BLASTS.clear();
    }

    static void tick() {
        if (!BLASTS.isEmpty()) {
            int each = LOOKS / BLASTS.size();
            BLASTS.removeIf(b -> grow(b, each));
        }
    }

    /** Returns true when it is over. Its caster gone, it stops where it is. */
    private static boolean grow(Blast b, int looks) {
        Entity caster = b.level.getEntity(b.caster);
        if (caster == null) {
            return true;
        }
        boolean breaks = caster instanceof Player || b.level.getGameRules().get(GameRules.MOB_GRIEFING);
        BlockPos centre = BlockPos.containing(b.at);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int r = b.shell;
        // Resumes the walk over the cube around this shell; most of it is skipped by the test on the distance.
        for (; b.x <= 2 * r; b.x++, b.y = 0) {
            for (; b.y <= 2 * r; b.y++, b.z = 0) {
                for (; b.z <= 2 * r; b.z++) {
                    int dx = b.x - r;
                    int dy = b.y - r;
                    int dz = b.z - r;
                    int d = dx * dx + dy * dy + dz * dz;
                    if (d > r * r || d <= (r - 1) * (r - 1) && r > 0) {
                        continue;
                    }
                    if (looks-- <= 0) {
                        return false; // on from here next tick
                    }
                    if (breaks) {
                        vanish(b.level, caster, pos.setWithOffset(centre, dx, dy, dz));
                    }
                }
            }
        }
        if (!b.quiet) {
            front(b, caster, r);
        }
        b.shell++;
        b.x = 0;
        b.y = 0;
        b.z = 0;
        return b.shell > b.radius;
    }

    private static void vanish(ServerLevel level, Entity caster, BlockPos pos) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0 && (state.getBlock().getExplosionResistance() < HOLDS
                || state.is(Bolt.HARD_ROCK))
                && level.mayInteract(caster, pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** The edge of the blast passes over whoever is there, once each. */
    private static void front(Blast b, Entity caster, int r) {
        for (LivingEntity e : Areas.inside(b.level, b.at, r + 0.5)) {
            if (!CastManager.blastSpares(caster, e) && b.hit.add(e.getUUID())) {
                double share = 1.0 - 0.67 * r / b.radius;
                e.hurtServer(b.level, SpellDamage.blast(b.level, caster), (float) (DAMAGE * share * b.strength));
                Areas.shove(e, e.getBoundingBox().getCenter().subtract(b.at).normalize().scale(1.5 * share).add(0.0, 0.4, 0.0));
            }
        }
        CastManager.setOff(b.level, b.at, r, null);
        for (int i = 0; i < 6 + r; i++) {
            Vec3 p = b.at.add(Bolt.withSpread(new Vec3(0.0, 1.0, 0.0), 360.0).scale(r));
            b.level.sendParticles(i % 3 == 0 ? FRONT : ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.3, 0.3, 0.3,
                    0.02);
        }
    }
}
