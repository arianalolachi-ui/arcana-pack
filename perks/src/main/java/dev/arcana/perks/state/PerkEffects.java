package dev.arcana.perks.state;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkShots;
import dev.arcana.perks.engine.Perks;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Collections;
import java.util.List;

/** What perks do to the player who has them. What they do to staff shots is in {@link PerkShots}. */
public final class PerkEffects {

    /** Fleet Feet: half the normal walking speed on top, per copy. */
    private static final double SPEED_PER_COPY = 0.5;

    private PerkEffects() {
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof Player player) || !protects(player, source));
    }

    private static boolean protects(Player player, DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.LAVA)
                && PerkManager.has(player, Perks.FIREPROOF)) {
            return true;
        }
        return source.is(DamageTypeTags.IS_EXPLOSION) && PerkManager.has(player, Perks.BLASTPROOF);
    }

    /** The damage a player takes, after their perks (called by the LivingEntity mixin). */
    public static float damageTaken(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof Player player && source.is(DamageTypeTags.IS_PROJECTILE)) {
            return (float) (amount * PerkShots.projectileDamageTaken(PerkManager.taken(player)));
        }
        return amount;
    }

    /** Sets the attribute changes that go with these perks, and takes away those that don't. */
    static void applyAttributes(ServerPlayer player, List<String> taken) {
        set(player, Attributes.MOVEMENT_SPEED, Perks.FLEET_FEET,
                SPEED_PER_COPY * Collections.frequency(taken, Perks.FLEET_FEET.id()),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        double steady = taken.contains(Perks.UNSHAKEN.id()) ? 1.0 : 0.0;
        set(player, Attributes.KNOCKBACK_RESISTANCE, Perks.UNSHAKEN, steady, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Perks.UNSHAKEN, steady,
                AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, Perk perk, double amount,
                            AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0.0) {
            instance.removeModifier(ArcanaPerks.id(perk.id()));
        } else {
            instance.addOrUpdateTransientModifier(new AttributeModifier(ArcanaPerks.id(perk.id()), amount, operation));
        }
    }
}
