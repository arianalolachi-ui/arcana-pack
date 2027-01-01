package dev.arcana.perks.state;

import dev.arcana.materials.sim.Material;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.flask.FlaskItem;
import dev.arcana.perks.engine.BellyRules;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.engine.MatterRules;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkBody;
import dev.arcana.perks.engine.PerkShots;
import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.cast.BoltHit;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * What perks do to the player who has them: protections, health, attributes. What they do to staff shots is in
 * {@link PerkShots}, what a hit sets off in {@link WhenHurt}.
 *
 * <p>Health is in the pack's points. A player has 100 of them, whatever number the game keeps: with the bestiary's
 * health rules on that is 100 as well, without them it is Minecraft's 20 ({@link #point}).
 */
public final class PerkEffects {

    /** Fleet Feet: half the normal walking speed on top, per copy. */
    private static final double SPEED_PER_COPY = 0.5;
    /** Deep Breath: how much of the water's drag goes away. */
    private static final double SWIM_EASE = 0.8;
    /** Battle Lift: how near, in blocks. */
    private static final double LIFT_RANGE = 27.0;

    /** Each player's health just before the hit that is being dealt. */
    private static final Map<Player, Float> HEALTH_BEFORE = new WeakHashMap<>();

    private PerkEffects() {
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof Player player) || !protects(player, source));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer player) || !cheatsDeath(player, source));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Enemy && !Allies.isFriend(entity) && entity.level() instanceof ServerLevel level) {
                enemyDied(level, entity);
                FoePerks.died(level, entity, source);
                MatterPerks.died(level, entity);
                Allies.died(level, entity);
            }
        });
    }

    /** Battle Lift: it only has to die near you, whoever or whatever killed it (as in Noita). */
    private static void enemyDied(ServerLevel level, LivingEntity enemy) {
        for (ServerPlayer player : level.players()) {
            if (PerkManager.has(player, Perks.BATTLE_LIFT) && player.distanceToSqr(enemy) <= LIFT_RANGE * LIFT_RANGE) {
                Levitation.refill(player, PerkBody.LIFT_SECONDS);
            }
        }
    }

    private static boolean protects(Player player, DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.LAVA)
                && (PerkManager.has(player, Perks.FIREPROOF) || PerkManager.has(player, Perks.OIL_VEINS)
                || PerkManager.has(player, Perks.FROST_STEP))) {
            return true;
        }
        if (source.is(ModDamage.BLIGHT) && (PerkManager.has(player, Perks.BLIGHTPROOF)
                || PerkManager.has(player, Perks.FUME_VEINS))) {
            return true;
        }
        if ((isLightning(source) || source.is(ModDamage.SHOCK))
                && (PerkManager.has(player, Perks.INSULATED) || PerkManager.has(player, Perks.STORM_WITHIN))) {
            return true;
        }
        if (isBlow(source) && PerkManager.has(player, Perks.IRON_HIDE)) {
            return true;
        }
        return source.is(DamageTypeTags.IS_EXPLOSION)
                && (PerkManager.has(player, Perks.BLASTPROOF) || PerkManager.has(player, Perks.BURSTING_FOES));
    }

    /** A staff's lightning or an enemy's, but not an explosion. */
    private static boolean isLightning(DamageSource source) {
        return source instanceof BoltHit bolt && bolt.electric()
                || source.is(EnemyDamage.SHOT) && source instanceof EnemyDamage.FromShot shot && shot.shot().electric();
    }

    private static boolean isBlow(DamageSource source) {
        return source.is(EnemyDamage.BLOW) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.PLAYER_ATTACK);
    }

    /** The damage a player takes, after their perks (called by the LivingEntity mixin, before every hit). */
    public static float damageTaken(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof Player player)) {
            return amount;
        }
        HEALTH_BEFORE.put(player, player.getHealth());
        List<String> taken = PerkManager.taken(player);
        double share = MatterPerks.isClean(player) ? MatterRules.spotless(taken) : 1.0;
        share *= source.is(DamageTypeTags.IS_FIRE) ? AllyRules.fire(taken) : 1.0;
        return (float) (amount * share * PerkBody.damageTaken(taken, source.is(DamageTypeTags.IS_PROJECTILE),
                source.is(DamageTypeTags.IS_EXPLOSION)));
    }

    // ---- Health ----

    /** One of the pack's points in the numbers the game keeps for this player. */
    static double point(LivingEntity player) {
        return player.getAttributeBaseValue(Attributes.MAX_HEALTH) / 100.0;
    }

    /** A player's maximum health after their perks (called by the LivingEntity mixin, on both sides). */
    public static float maxHealth(LivingEntity entity, float max) {
        if (!(entity instanceof Player player)) {
            return max;
        }
        List<String> taken = PerkManager.taken(player);
        double point = point(player);
        return taken.isEmpty() ? max : (float) (PerkBody.maximum(max / point, taken) * point);
    }

    public static boolean nearlyDead(Player player) {
        double point = point(player);
        return PerkBody.nearlyDead(player.getHealth() / point, player.getMaxHealth() / point);
    }

    /**
     * Last Thread, then Second Wind. Neither stands in the way of /kill or of falling out of the world.
     *
     * @return true if the player lives on; their health is set
     */
    private static boolean cheatsDeath(ServerPlayer player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        double point = point(player);
        if (PerkBody.threadHolds(PerkManager.taken(player), HEALTH_BEFORE.getOrDefault(player, 0.0F) / point)) {
            player.setHealth((float) (PerkBody.LAST_THREAD_HEALTH * point));
            show(player, "Last Thread held!", SoundEvents.TRIDENT_RETURN, 12);
            return true;
        }
        if (PerkManager.useSecondWind(player)) {
            player.setHealth((float) (PerkBody.SECOND_WIND_HEALTH * point)); // never past the maximum
            show(player, "Second Wind! Back on your feet.", SoundEvents.TOTEM_USE, 60);
            return true;
        }
        return false;
    }

    private static void show(ServerPlayer player, String text, SoundEvent sound, int sparks) {
        player.sendOverlayMessage(Component.literal(text));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.8F, 1.0F);
        player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY(0.5), player.getZ(),
                sparks, 0.3, 0.6, 0.3, 0.3);
    }

    /** What a perk leaves in the world: once, in front of whoever took it. */
    static void gift(ServerPlayer player, Perk perk) {
        if (perk == Perks.SKYFALL_STONE) {
            SkyBeam.give(player);
        } else if (perk == Perks.FULL_BELLY) {
            SkyBeam.layAhead(player, FlaskItem.full(Material.BLOOD), 0.0F);
        } else if (perk == Perks.OOZE_GARDEN || perk == Perks.QUEASY_VERMIN) {
            SkyBeam.layAhead(player, FlaskItem.full(Material.SLIME), 0.0F);
        }
    }

    /**
     * What a copy of a perk changes about every player, once. The player's attributes are already up to date.
     *
     * @param before the perks that were taken before this copy
     */
    static void change(ServerPlayer player, Perk perk, List<String> before) {
        if (perk == Perks.STOUT_HEART) {
            // Half of what they have now, and they feel that much better at once. With Brittle Fury there is nothing
            // to gain.
            if (!before.contains(Perks.BRITTLE_FURY.id())) {
                float now = player.getMaxHealth();
                double point = point(player);
                double full = PerkBody.maximum(player.getAttributeValue(Attributes.MAX_HEALTH) / point, before) * point;
                PerkManager.gainHealth(player, PerkBody.HEART_GAIN * full
                        / player.getAttributeBaseValue(Attributes.MAX_HEALTH));
                player.setHealth(player.getHealth() + player.getMaxHealth() - now);
            }
        } else if (perk == Perks.BRITTLE_FURY) {
            player.setHealth(player.getMaxHealth());
        } else if (perk == Perks.FULL_BELLY) {
            Drinking.fillTo(player, BellyRules.START);
        } else {
            StaffUpgrades.change(player, perk);
        }
    }

    // ---- Attributes ----

    /** Sets the attribute changes that go with these perks, and takes away those that don't. Cheap to repeat. */
    static void applyAttributes(ServerPlayer player, List<String> taken, double healthGained) {
        // Saved with the player, unlike the others: the game cuts their health down to the maximum while loading them.
        set(player, Attributes.MAX_HEALTH, Perks.STOUT_HEART,
                healthGained * player.getAttributeBaseValue(Attributes.MAX_HEALTH),
                AttributeModifier.Operation.ADD_VALUE, true);
        set(player, Attributes.MOVEMENT_SPEED, Perks.FLEET_FEET,
                SPEED_PER_COPY * Collections.frequency(taken, Perks.FLEET_FEET.id()),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        set(player, Attributes.MOVEMENT_SPEED, Perks.MANY_LEGS, AllyRules.speed(taken),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        double steady = taken.contains(Perks.UNSHAKEN.id()) ? 1.0 : 0.0;
        set(player, Attributes.KNOCKBACK_RESISTANCE, Perks.UNSHAKEN, steady, AttributeModifier.Operation.ADD_VALUE, false);
        set(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Perks.UNSHAKEN, steady,
                AttributeModifier.Operation.ADD_VALUE, false);
        set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, Perks.DEEP_BREATH,
                taken.contains(Perks.DEEP_BREATH.id()) ? SWIM_EASE : 0.0, AttributeModifier.Operation.ADD_VALUE, false);
        set(player, Levitation.TIME, Perks.LONG_FLIGHT, PerkBody.flightTime(taken) - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        set(player, Levitation.SPEED, Perks.HASTY_FLIGHT, PerkBody.flightSpeed(taken) - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        set(player, Levitation.REFILL, Perks.COPYCAT_SPIRIT, AllyRules.flightRefill(taken) - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        double gravity = PerkBody.gravity(taken);
        set(player, Attributes.GRAVITY, Perks.HASTY_FLIGHT, gravity - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        // Heavier, but a jump still has to clear a block.
        set(player, Attributes.JUMP_STRENGTH, Perks.HASTY_FLIGHT, Math.sqrt(gravity) - 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        set(player, StainEffects.DRYING, Perks.SHEDDING_CLOAK, Collections.frequency(taken, Perks.SHEDDING_CLOAK.id()),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
        MatterPerks.refresh(player, taken);
        Legs.refresh(player, taken);
        nightEyes(player, taken.contains(Perks.OWL_EYES.id()));
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /** Owl Eyes is the game's own night vision, without end, sparkles or icon. That also tells ours from a potion's. */
    private static void nightEyes(ServerPlayer player, boolean on) {
        MobEffectInstance now = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = now != null && now.isInfiniteDuration() && now.isAmbient() && !now.isVisible();
        if (on && !ours) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0,
                    true, false, false));
        } else if (!on && ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, Perk perk, double amount,
                            AttributeModifier.Operation operation, boolean saved) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier now = instance.getModifier(ArcanaPerks.id(perk.id()));
        if (amount == 0.0) {
            if (now != null) {
                instance.removeModifier(now.id());
            }
        } else if (now == null || now.amount() != amount) {
            AttributeModifier wanted = new AttributeModifier(ArcanaPerks.id(perk.id()), amount, operation);
            if (saved) {
                instance.addOrReplacePermanentModifier(wanted);
            } else {
                instance.addOrUpdateTransientModifier(wanted);
            }
        }
    }
}
