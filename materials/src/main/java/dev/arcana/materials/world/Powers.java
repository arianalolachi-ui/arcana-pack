package dev.arcana.materials.world;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.compat.BestiaryHooks;
import dev.arcana.materials.compat.StavesHooks;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Power;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What magic liquids do to whoever wears or has drunk them ({@link Power}). Other mods can ask {@link #has}. What needs
 * the staves or the bestiary only happens with those mods there.
 */
public final class Powers {
    private static final boolean STAVES = FabricLoader.getInstance().isModLoaded("arcana_staves");
    private static final boolean BESTIARY = FabricLoader.getInstance().isModLoaded("arcana_bestiary");

    private static final Identifier HASTE = ArcanaMaterials.id("haste");
    static final Identifier LIFT = ArcanaMaterials.id("lift");
    private static final int BLINK_TRIES = 24;
    /** Ticks an effect that is given again at every look lasts: a bit longer than until the next. */
    private static final int HOLDS = 15;
    /** An enemy that has lost its mind changes sides about every this many looks, for this many ticks. */
    private static final int WAVERS = 12;
    private static final int WAVERS_FOR = 40;
    private static final double STAGGER = 0.18;

    /** Game time of the next jump of whoever wears or has drunk {@link Power#BLINK}. */
    private static final Map<LivingEntity, Long> JUMPS = new WeakHashMap<>();

    /** A power given by a spell, and the game time it lasts until. One at a time is all there is so far. */
    private record Gift(Power power, long until) {
    }

    private static final Map<LivingEntity, Gift> GIFTS = new WeakHashMap<>();

    private Powers() {
    }

    static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !has(victim, Power.WARD));
    }

    /** All a creature has now, as {@link Power#bit}s. On the client only right for itself and for stains. */
    public static int of(LivingEntity creature) {
        int own = Power.of(StainEffects.of(creature)) | Drinking.of(creature).powers();
        if (GIFTS.isEmpty() || creature.level().isClientSide()) {
            return own;
        }
        Gift gift = GIFTS.get(creature);
        return gift != null && creature.level().getGameTime() < gift.until() ? own | gift.power().bit() : own;
    }

    /** For this many ticks a creature has a power without a liquid. */
    public static void grant(LivingEntity creature, Power power, int ticks) {
        GIFTS.values().removeIf(g -> g.until() <= creature.level().getGameTime());
        GIFTS.put(creature, new Gift(power, creature.level().getGameTime() + ticks));
    }

    public static boolean has(LivingEntity creature, Power power) {
        return power.in(of(creature));
    }

    /** What a hit does to a creature once both sides' powers have had their say. */
    public static float damage(LivingEntity victim, DamageSource source, float amount) {
        int attacker = source.getEntity() instanceof LivingEntity by ? of(by) : 0;
        return (float) Power.damage(amount, attacker, of(victim));
    }

    /** Walking and rising speed; to be called whenever stains or the stomach have changed. */
    public static void refresh(LivingEntity creature) {
        int powers = of(creature);
        StainEffects.set(creature, Attributes.MOVEMENT_SPEED, HASTE, Power.HASTE.in(powers) ? Power.HASTE_ADDS : 0);
        if (STAVES) {
            StavesHooks.lift(creature, LIFT, Power.LIFT.in(powers) ? Power.LIFT_ADDS : 0);
        }
    }

    /** What happens by and by. Called at every look at a creature, {@code seconds} apart. */
    static void tick(ServerLevel level, LivingEntity creature, double seconds) {
        int powers = of(creature);
        if (!Power.BLINK.in(powers)) {
            JUMPS.remove(creature);
        }
        if (powers == 0) {
            return;
        }
        RandomSource random = creature.getRandom();
        if (Power.BLINK.in(powers)) {
            blink(level, creature, random);
        }
        if (Power.MEND.in(powers) && creature.getHealth() < creature.getMaxHealth()) {
            // Not through heal(), which counts a player's health in half-hearts.
            creature.setHealth(Math.min(creature.getMaxHealth(),
                    creature.getHealth() + (float) (Power.MENDS * seconds * ModDamage.share(creature))));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, creature.getX(), creature.getY(0.6), creature.getZ(), 1,
                    0.3, 0.4, 0.3, 0);
        }
        if (Power.VEIL.in(powers)) {
            creature.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, HOLDS, 0, true, false, false));
        }
        if (Power.MANA.in(powers) && STAVES && creature instanceof ServerPlayer player) {
            StavesHooks.charge(player, Power.MANA_ADDS * seconds);
        }
        if (!(creature instanceof ServerPlayer)) {
            if (Power.MUDDLE.in(powers) && creature.onGround()) {
                double way = random.nextDouble() * Math.PI * 2;
                creature.push(Math.cos(way) * STAGGER, 0, Math.sin(way) * STAGGER);
            }
            if (BESTIARY && Power.CHARM.in(powers)) {
                BestiaryHooks.charm(creature, HOLDS);
            } else if (BESTIARY && (Power.MUDDLE.in(powers) || Power.RAGE.in(powers)) && random.nextInt(WAVERS) == 0) {
                BestiaryHooks.charm(creature, WAVERS_FOR);
            }
        }
    }

    private static void blink(ServerLevel level, LivingEntity creature, RandomSource random) {
        long now = level.getGameTime();
        // At random, as often as an average of so many seconds makes it.
        long next = JUMPS.computeIfAbsent(creature, c -> now + wait(random));
        if (now < next) {
            return;
        }
        JUMPS.put(creature, now + (long) (Power.BLINK_RESTS * 20) + wait(random));
        for (int i = 0; i < BLINK_TRIES; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            if (way.lengthSqr() < 1.0E-4) {
                continue;
            }
            double far = Power.BLINK_LEAST + (Power.BLINK_MOST - Power.BLINK_LEAST) * random.nextDouble();
            if (hop(level, creature, creature.position().add(way.normalize().scale(far)))) {
                return;
            }
        }
    }

    private static long wait(RandomSource random) {
        return (long) (-Math.log(1.0 - random.nextDouble()) * Power.BLINK_WAITS * 20);
    }

    /** Puts a creature there, if there is room for it. */
    private static boolean hop(ServerLevel level, LivingEntity creature, Vec3 to) {
        Vec3 from = creature.position();
        BlockPos feet = BlockPos.containing(to);
        AABB body = creature.getBoundingBox().move(to.subtract(from));
        if (!level.isInWorldBounds(feet) || !level.isLoaded(feet) || !level.noCollision(creature, body)
                || level.containsAnyLiquid(body)) {
            return false;
        }
        creature.teleportTo(level, to.x, to.y, to.z, Set.of(), creature.getYRot(), creature.getXRot(), true);
        creature.resetFallDistance();
        for (Vec3 at : new Vec3[]{from, to}) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.7F, 1.2F);
            level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 30, 0.3, 0.6, 0.3, 0.4);
        }
        return true;
    }
}
