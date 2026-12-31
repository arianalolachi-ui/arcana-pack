package dev.arcana.materials.registry;

import dev.arcana.materials.ArcanaMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Damage from materials (data/arcana_materials/damage_type). Amounts are in the pack's points: players have 100. */
public final class ModDamage {
    public static final ResourceKey<DamageType> BLACK_POWDER = key("black_powder");
    public static final ResourceKey<DamageType> ACID = key("acid");
    public static final ResourceKey<DamageType> MOLTEN_ROCK = key("molten_rock");
    /** Blight gas, blighted rock, and sludge in your clothes: what a perk against poison should stop. */
    public static final ResourceKey<DamageType> BLIGHT = key("blight");

    /** Venom on the skin or in the stomach. */
    public static final ResourceKey<DamageType> VENOM = key("venom");

    /** Electricity in water or metal: what a perk against lightning should stop. */
    public static final ResourceKey<DamageType> SHOCK = key("shock");

    /** Freezing liquid and its mist, on the skin or in the stomach. */
    public static final ResourceKey<DamageType> COLD = key("cold");

    /** Drinking on a full stomach. */
    public static final ResourceKey<DamageType> OVERFULL = key("overfull");

    private static final double PACK_HEALTH = 100.0;

    private ModDamage() {
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaMaterials.id(name));
    }

    /**
     * Hurts a creature. A player without the pack's health rules (the bestiary mod is missing, or its game rule is
     * off) has 20 health instead of 100, so the hit shrinks to match.
     */
    public static boolean hurt(ServerLevel level, LivingEntity creature, ResourceKey<DamageType> type, double points) {
        return hurt(level, creature, source(level, type, null), points);
    }

    /** @param by who is to blame, or null */
    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, Entity by) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), null, by);
    }

    /** As above, with a source of its own. */
    public static boolean hurt(ServerLevel level, LivingEntity creature, DamageSource source, double points) {
        return creature.hurtServer(level, source, (float) (points * share(creature)));
    }

    /** What one of the pack's points is in this creature's health. */
    public static double share(LivingEntity creature) {
        return creature instanceof Player
                ? Math.min(1.0, creature.getAttributeBaseValue(Attributes.MAX_HEALTH) / PACK_HEALTH) : 1.0;
    }
}
