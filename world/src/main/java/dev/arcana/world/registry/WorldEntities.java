package dev.arcana.world.registry;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.rest.Pickup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class WorldEntities {

    private static final ResourceKey<EntityType<?>> PICKUP_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaWorld.id("pickup"));

    /** Something to take in a rest room. */
    public static final EntityType<Pickup> PICKUP = Registry.register(BuiltInRegistries.ENTITY_TYPE, PICKUP_KEY,
            EntityType.Builder.<Pickup>of(Pickup::new, MobCategory.MISC)
                    .sized(Pickup.SIZE, Pickup.SIZE).fireImmune().noLootTable()
                    .clientTrackingRange(6).updateInterval(20).build(PICKUP_KEY));

    private WorldEntities() {
    }

    public static void init() {
    }
}
