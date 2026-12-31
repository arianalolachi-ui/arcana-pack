package dev.arcana.bestiary.client;

import dev.arcana.bestiary.combat.ShotsPayload;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.registry.BestiaryParticles;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws the enemy shots the server says are in the air: a small picture that moves smoothly from one packet's place to
 * the next, and a trail behind it.
 */
public final class ShotParticles {

    private static final int FULL_BRIGHT = 0xF000F0;
    /** A shot no packet mentions for this many ticks is gone, whatever happened to the last packet. */
    private static final int LOST_TICKS = 20;
    private static final ParticleOptions SLUDGE_TRAIL = new DustParticleOptions(0x4FBF5A, 0.6f);
    private static final ParticleOptions ACID_TRAIL = new DustParticleOptions(0xB8E03A, 0.6f);
    private static final ParticleOptions GLITTER_TRAIL = new DustParticleOptions(0xD96BFF, 0.5f);
    private static final ParticleOptions SEED_TRAIL = new DustParticleOptions(0xFF7AC8, 0.4f);
    private static final ParticleOptions HEAL_TRAIL = new DustParticleOptions(0x7CFFB0, 0.5f);
    private static final ParticleOptions CURSE_TRAIL = new DustParticleOptions(0xFF3040, 0.6f);
    private static final ParticleOptions ORB_TRAIL = new DustParticleOptions(0x8A5CFF, 0.7f);
    private static final ParticleOptions GRUDGE_TRAIL = new DustParticleOptions(0xFF6AD8, 0.7f);
    private static final ParticleOptions PELLET_TRAIL = new DustParticleOptions(0xFFD27A, 0.35f);

    private static final Map<EnemyShot, SpriteSet> SPRITES = new EnumMap<>(EnemyShot.class);
    private static final Map<Integer, Flying> FLYING = new HashMap<>();

    private ShotParticles() {
    }

    public static void init() {
        for (EnemyShot kind : EnemyShot.values()) {
            ParticleProviderRegistry.getInstance().register(BestiaryParticles.of(kind), sprites -> {
                SPRITES.put(kind, sprites);
                return (options, level, x, y, z, dx, dy, dz, random) -> new Flying(level, kind, new Vec3(x, y, z));
            });
        }
        ClientPlayNetworking.registerGlobalReceiver(ShotsPayload.TYPE, (payload, context) -> show(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> FLYING.clear());
    }

    private static void show(ShotsPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Map<Integer, Flying> still = new HashMap<>();
        for (ShotsPayload.Seen seen : payload.shots()) {
            Flying particle = FLYING.remove(seen.id());
            if (particle == null || !particle.isAlive()) {
                particle = new Flying(mc.level, seen.kind(), seen.pos());
                mc.particleEngine.add(particle);
            }
            particle.target = seen.pos();
            particle.unseen = 0;
            still.put(seen.id(), particle);
        }
        FLYING.values().forEach(SingleQuadParticle::remove);
        FLYING.clear();
        FLYING.putAll(still);
    }

    private static final class Flying extends SingleQuadParticle {
        private final EnemyShot kind;
        private final SpriteSet sprites;
        private Vec3 target;
        private int unseen;

        private Flying(ClientLevel level, EnemyShot kind, Vec3 at) {
            super(level, at.x, at.y, at.z, SPRITES.get(kind).first());
            this.kind = kind;
            this.sprites = SPRITES.get(kind);
            this.target = at;
            this.quadSize = switch (kind) {
                case BOMB -> 0.2f;
                case GLITTERBOMB, GRENADE -> 0.15f;
                case ICE_SHARD -> 0.2f;
                case RIFLE_ROUND -> 0.12f;
                case SLUG -> 0.08f;
                case STORM_ORB -> 0.34f;
                case BOULDER -> 0.36f;
                case SEED -> 0.13f;
                case SHELL -> 0.17f;
                case HEAL -> 0.16f;
                case FLAME -> 0.1f;
                case FROST_BALL -> 0.3f;
                case CURSE -> 0.22f;
                case COCKTAIL, FLASK -> 0.2f;
                case FLARE -> 0.26f;
                case BROOD -> 0.3f;
                case PELLET -> 0.09f;
                case FIREBALL -> 0.32f;
                case SLUDGE, ACID, ACID_BURST -> 0.24f;
                case EMBER -> 0.17f;
                case WELD -> 0.13f;
                case ORB -> 0.36f;
                case EMBERFALL -> 0.34f;
                case SPOUT -> 0.24f;
                case SEEKER -> 0.24f;
                case SPARKLET -> 0.12f;
                case SLAM -> 0.3f;
                case BEAD, WROTH_SPLINTER -> 0.14f;
                case WROTH_BEAD -> 0.18f;
                case GRUDGE -> 0.32f;
                case WRATH -> 0.38f;
            };
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            oRoll = roll;
            if (++unseen > LOST_TICKS) {
                remove();
                return;
            }
            Vec3 from = new Vec3(x, y, z);
            setPos(target.x, target.y, target.z);
            age++;
            double moved = from.distanceTo(target);
            switch (kind) {
                case BOMB -> {
                    roll += (float) Math.min(0.6, moved * 0.8);
                    puff(ParticleTypes.SMOKE, target, 0.02);
                    if (age % 2 == 0) {
                        puff(ParticleTypes.SMALL_FLAME, target.add(0.0, quadSize, 0.0), 0.01);
                    }
                }
                case GLITTERBOMB -> {
                    roll += (float) Math.min(0.8, moved);
                    along(from, target, 0.3, GLITTER_TRAIL);
                    puff(GLITTER_TRAIL, target, 0.05);
                }
                case FLARE -> {
                    along(from, target, 0.25, ParticleTypes.FLAME);
                    puff(ParticleTypes.SMOKE, from, 0.02);
                }
                case BROOD -> along(from, target, 0.4, ParticleTypes.SMOKE);
                case PELLET -> along(from, target, 0.25, PELLET_TRAIL);
                case FIREBALL -> {
                    setSprite(sprites.get(age % 8, 8));
                    along(from, target, 0.3, ParticleTypes.FLAME);
                    puff(ParticleTypes.SMOKE, from, 0.02);
                }
                case SLUDGE -> along(from, target, 0.3, SLUDGE_TRAIL);
                case ACID, ACID_BURST -> along(from, target, 0.3, ACID_TRAIL);
                case ICE_SHARD -> along(from, target, 0.45, ParticleTypes.SNOWFLAKE);
                case RIFLE_ROUND -> along(from, target, 0.5, PELLET_TRAIL);
                case SLUG -> along(from, target, 0.7, PELLET_TRAIL);
                case GRENADE -> {
                    roll += (float) Math.min(0.8, moved);
                    puff(ParticleTypes.SMOKE, target, 0.02);
                }
                case BOULDER -> roll += 0.25f;
                case SHELL -> {
                    roll += (float) Math.min(0.8, moved);
                    along(from, target, 0.4, ParticleTypes.SMOKE);
                }
                case HEAL -> along(from, target, 0.4, HEAL_TRAIL);
                case FLAME -> {
                    quadSize += 0.015f;
                    along(from, target, 0.25, ParticleTypes.FLAME);
                }
                case FROST_BALL -> {
                    roll += 0.3f;
                    along(from, target, 0.25, ParticleTypes.SNOWFLAKE);
                }
                case CURSE -> along(from, target, 0.25, CURSE_TRAIL);
                case COCKTAIL -> {
                    roll += 0.35f;
                    along(from, target, 0.4, ParticleTypes.SMALL_FLAME);
                }
                case FLASK -> roll += 0.35f;
                case SEED -> along(from, target, 0.3, SEED_TRAIL);
                case STORM_ORB -> {
                    roll = age * 0.7f;
                    along(from, target, 0.3, ParticleTypes.ELECTRIC_SPARK);
                    puff(ParticleTypes.ELECTRIC_SPARK, target, 0.5);
                }
                case EMBER -> along(from, target, 0.3, ParticleTypes.SMALL_FLAME);
                case WELD -> along(from, target, 0.25, ParticleTypes.ELECTRIC_SPARK);
                case ORB -> {
                    roll += 0.15f;
                    if (age % 2 == 0) {
                        puff(ORB_TRAIL, target, 0.02);
                    }
                }
                case EMBERFALL, SPOUT -> {
                    setSprite(sprites.get(age % 8, 8));
                    along(from, target, 0.4, ParticleTypes.FLAME);
                }
                case SEEKER, SPARKLET -> {
                    roll += 0.5f;
                    along(from, target, 0.4, ParticleTypes.ELECTRIC_SPARK);
                }
                case BEAD, WROTH_BEAD, WROTH_SPLINTER -> along(from, target, 0.35, GRUDGE_TRAIL);
                case GRUDGE, WRATH -> {
                    roll += 0.2f;
                    along(from, target, 0.25, GRUDGE_TRAIL);
                    puff(ParticleTypes.WITCH, target, 0.05);
                }
                // It swells until it goes off.
                case SLAM -> {
                    quadSize = 0.3f + age * 0.07f;
                    roll += 0.2f + age * 0.02f;
                }
            }
        }

        private void puff(ParticleOptions particle, Vec3 at, double speed) {
            level.addParticle(particle, at.x, at.y, at.z, (random.nextDouble() - 0.5) * speed, random.nextDouble() * speed,
                    (random.nextDouble() - 0.5) * speed);
        }

        private void along(Vec3 from, Vec3 to, double spacing, ParticleOptions particle) {
            int n = (int) Math.min(8, Math.ceil(from.distanceTo(to) / spacing));
            for (int i = 0; i < n; i++) {
                Vec3 at = from.lerp(to, i / (double) n);
                level.addParticle(particle, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }

        @Override
        public int getLightCoords(float partialTick) {
            return kind == EnemyShot.BOMB || kind == EnemyShot.BROOD || kind == EnemyShot.GRENADE || kind == EnemyShot.BOULDER
                    || kind == EnemyShot.SHELL || kind == EnemyShot.FLASK ? super.getLightCoords(partialTick) : FULL_BRIGHT;
        }
    }
}
