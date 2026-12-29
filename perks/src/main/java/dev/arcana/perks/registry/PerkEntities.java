package dev.arcana.perks.registry;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.spirit.CopycatSpirit;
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

    private static final ResourceKey<EntityType<?>> SPIRIT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("copycat_spirit"));

    /** The companion of the Copycat Spirit perk. */
    public static final EntityType<CopycatSpirit> SPIRIT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SPIRIT_KEY,
            EntityType.Builder.<CopycatSpirit>of(CopycatSpirit::new, MobCategory.MISC)
                    .sized(CopycatSpirit.SIZE, CopycatSpirit.SIZE).fireImmune().noLootTable().noSave().noSummon()
                    .clientTrackingRange(5).updateInterval(2).build(SPIRIT_KEY));

    private PerkEntities() {
    }

    public static void init() {
    }
}
