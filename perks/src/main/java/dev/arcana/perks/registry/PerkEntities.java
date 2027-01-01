package dev.arcana.perks.registry;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.spirit.CopycatSpirit;
import dev.arcana.perks.spirit.FamishedSpirit;
import dev.arcana.perks.spirit.SmallSpirit;
import dev.arcana.perks.spirit.Sprout;
import dev.arcana.perks.spirit.Weaver;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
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

    private static final ResourceKey<EntityType<?>> FAMISHED_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("famished_spirit"));

    /** The companion of the Famished Spirit perk. */
    public static final EntityType<FamishedSpirit> FAMISHED = Registry.register(BuiltInRegistries.ENTITY_TYPE, FAMISHED_KEY,
            EntityType.Builder.<FamishedSpirit>of(FamishedSpirit::new, MobCategory.MISC)
                    .sized(FamishedSpirit.SIZE, FamishedSpirit.SIZE).fireImmune().noLootTable().noSave().noSummon()
                    .clientTrackingRange(5).updateInterval(2).build(FAMISHED_KEY));

    private static final ResourceKey<EntityType<?>> SMALL_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("small_spirit"));

    /** Comes with all three ghost perks. */
    public static final EntityType<SmallSpirit> SMALL_SPIRIT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SMALL_KEY,
            EntityType.Builder.<SmallSpirit>of(SmallSpirit::new, MobCategory.MISC)
                    .sized(SmallSpirit.SIZE, SmallSpirit.SIZE).fireImmune().noLootTable().noSave().noSummon()
                    .clientTrackingRange(5).updateInterval(2).build(SMALL_KEY));

    private static final ResourceKey<EntityType<?>> WEAVER_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("weaver"));

    /** The spider of Weaver's Company. */
    public static final EntityType<Weaver> WEAVER = Registry.register(BuiltInRegistries.ENTITY_TYPE, WEAVER_KEY,
            EntityType.Builder.<Weaver>of(Weaver::new, MobCategory.MISC)
                    .sized(Weaver.SIZE, Weaver.SIZE).fireImmune().noLootTable().noSave().noSummon()
                    .clientTrackingRange(5).updateInterval(2).build(WEAVER_KEY));

    private static final ResourceKey<EntityType<?>> SPROUT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaPerks.id("sprout"));

    /** The walking mushroom of Sprouting Dead and Ooze Garden. */
    public static final EntityType<Sprout> SPROUT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SPROUT_KEY,
            EntityType.Builder.<Sprout>of(Sprout::new, MobCategory.MONSTER)
                    .sized(0.7F, 0.9F).eyeHeight(0.6F).noLootTable().clientTrackingRange(5).build(SPROUT_KEY));

    private PerkEntities() {
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(SPROUT, Sprout.attributes());
    }
}
