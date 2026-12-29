package dev.arcana.perks.registry;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.altar.PerkPickup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class PerkEntities {

    private static final ResourceKey<EntityType<?>> PICKUP_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("perk"));

    /** A perk lying at an altar. */
    public static final EntityType<PerkPickup> PERK = Registry.register(BuiltInRegistries.ENTITY_TYPE, PICKUP_KEY,
            EntityType.Builder.<PerkPickup>of(PerkPickup::new, MobCategory.MISC)
                    .sized(PerkPickup.SIZE, PerkPickup.SIZE).fireImmune().noLootTable()
                    .clientTrackingRange(6).updateInterval(20).build(PICKUP_KEY));

    private PerkEntities() {
    }

    public static void init() {
    }
}
