package dev.arcana.materials.world;

import com.mojang.serialization.Codec;
import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.sim.Stains;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/**
 * The stains a creature wears, and what they do. This is also what other mods use: {@link #of} on both sides,
 * {@link #splash} and {@link #clean} on the server, and the player attribute {@link #DRYING} for how fast they drop off.
 * {@link Bodies} puts stains on and takes them off.
 */
public final class StainEffects {
    /** How much more often a hit is critical for whoever wears {@link Stain#BLOODIED}: Noita's bonus is this small too. */
    public static final double BLOODIED_CRIT_CHANCE = 0.05;

    /** How fast stains drop off a player: 1 normally, more is faster. Change it with attribute modifiers. */
    public static final Holder<Attribute> DRYING = Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE,
            ArcanaMaterials.id("stain_drying"),
            new RangedAttribute("attribute.name.arcana_materials.stain_drying", 1.0, 0.0, 100.0).setSyncable(true));

    /** Worlds from before there were more than seven stains have a single number. */
    private static final Codec<List<Long>> SAVED = Codec.withAlternative(Codec.LONG.listOf(), Codec.LONG, List::of);
    private static final AttachmentType<List<Long>> WORN = AttachmentRegistry.create(ArcanaMaterials.id("stains"),
            b -> b.persistent(SAVED).syncWith(ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.all()));

    private static final int SWAYS = 80;
    private static final Identifier OOZY_SPEED = ArcanaMaterials.id("oozy");
    private static final double OOZY_SLOWS = 0.35;
    private static final Identifier OILY_FRICTION = ArcanaMaterials.id("oily");
    /** Share of the ground's grip that a full coat of oil takes away. */
    private static final double OILY_SLIPS = 0.8;

    private StainEffects() {
    }

    public static void init() {
        FabricDefaultAttributeRegistry.MODIFY.register(context -> context.modify(EntityTypes.PLAYER,
                (type, attributes) -> attributes.add(DRYING)));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !isBurning(source) || !of(entity).stopsFire());
        Powers.init();
    }

    private static boolean isBurning(DamageSource source) {
        return source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.IN_FIRE);
    }

    /** What a creature wears. Changing the result does nothing. Works on the client too, for every creature. */
    public static Stains of(LivingEntity creature) {
        return Stains.unpack(creature.getAttachedOrElse(WORN, Stains.CLEAN));
    }

    /** Splashes a creature with something, as a wound or a broken flask would. */
    public static void splash(LivingEntity creature, Stain with, double amount) {
        Stains s = of(creature);
        s.splash(with, amount);
        wear(creature, s);
    }

    public static void clean(LivingEntity creature) {
        wear(creature, new Stains());
    }

    static void wear(LivingEntity creature, Stains stains) {
        List<Long> now = stains.pack();
        if (now.equals(creature.getAttachedOrElse(WORN, Stains.CLEAN))) {
            return;
        }
        if (now.isEmpty()) {
            creature.removeAttached(WORN);
        } else {
            creature.setAttached(WORN, now);
        }
        set(creature, Attributes.MOVEMENT_SPEED, OOZY_SPEED,
                stains.has(Stain.OOZY) && Bleeding.of(creature) != Material.SLIME ? -OOZY_SLOWS * stains.cover(Stain.OOZY) : 0);
        set(creature, Attributes.FRICTION_MODIFIER, OILY_FRICTION,
                stains.has(Stain.OILY) ? -OILY_SLIPS * stains.cover(Stain.OILY) : 0);
        Powers.refresh(creature);
    }

    /** Strong drink, on the skin or in the stomach: the world sways for a moment. */
    public static void sway(LivingEntity creature) {
        creature.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SWAYS, 0, true, false, false));
    }

    /** Changes an attribute by this share of itself; 0 takes the change away. Nothing happens if it has no such attribute. */
    public static void set(LivingEntity creature, Holder<Attribute> attribute, Identifier id, double share) {
        AttributeInstance instance = creature.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (share == 0) {
            instance.removeModifier(id);
        } else {
            // In steps of 5%, so the attribute isn't sent again for every bit that dries.
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, Math.round(share * 20) / 20.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
