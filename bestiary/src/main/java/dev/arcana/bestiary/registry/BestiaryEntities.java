package dev.arcana.bestiary.registry;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.DamageType;
import dev.arcana.bestiary.engine.EnemyStats;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.GoldRules;
import dev.arcana.bestiary.engine.PlayerRules;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.mixin.RangedAttributeAccessor;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

import java.util.EnumMap;
import java.util.Map;

/** The enemies as Minecraft entities, one entity type each, and a spawn egg for each. */
public final class BestiaryEntities {

    private static final Map<EnemyType, EntityType<ArcanaEnemy>> TYPES = new EnumMap<>(EnemyType.class);
    private static final Map<EnemyType, Item> EGGS = new EnumMap<>(EnemyType.class);
    private static final ResourceKey<CreativeModeTab> EGG_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("spawn_eggs"));

    private static final ResourceKey<EntityType<?>> GOLD_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaBestiary.id("gold"));
    /** Gold on the ground. */
    public static final EntityType<GoldNugget> GOLD = Registry.register(BuiltInRegistries.ENTITY_TYPE, GOLD_KEY,
            EntityType.Builder.<GoldNugget>of(GoldNugget::new, MobCategory.MISC).sized(0.25f, 0.25f).fireImmune()
                    .noLootTable().clientTrackingRange(4).updateInterval(10).build(GOLD_KEY));
    private static final ResourceKey<EntityType<?>> DEEPWRIGHT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaBestiary.id("deepwright"));
    /** The boss at the bottom ({@link dev.arcana.bestiary.api.BossFight}). */
    public static final EntityType<Deepwright> DEEPWRIGHT = Registry.register(BuiltInRegistries.ENTITY_TYPE, DEEPWRIGHT_KEY,
            EntityType.Builder.<Deepwright>of(Deepwright::new, MobCategory.MONSTER).sized(2.9f, 2.9f).eyeHeight(1.45f).fireImmune()
                    .noLootTable().clientTrackingRange(8).updateInterval(1).build(DEEPWRIGHT_KEY));
    // Only pictures for the entity above: nobody gets these as items.
    private static final Item GOLD_SMALL = goldItem("gold_nugget");
    private static final Item GOLD_MEDIUM = goldItem("gold_lump");
    private static final Item GOLD_LARGE = goldItem("gold_heap");
    private static final Item BLOOD_SMALL = goldItem("blood_nugget");
    private static final Item BLOOD_MEDIUM = goldItem("blood_lump");
    private static final Item BLOOD_LARGE = goldItem("blood_heap");

    private BestiaryEntities() {
    }

    /** What a nugget of this much looks like. */
    public static Item goldItem(int amount, boolean blood) {
        if (blood) {
            return amount >= 1000 ? BLOOD_LARGE : amount > GoldRules.SMALLEST ? BLOOD_MEDIUM : BLOOD_SMALL;
        }
        return amount >= 1000 ? GOLD_LARGE : amount > GoldRules.SMALLEST ? GOLD_MEDIUM : GOLD_SMALL;
    }

    private static Item goldItem(String path) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaBestiary.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
    }

    /** Far more than any enemy has. */
    private static final double MOST_HEALTH = 100_000.0;

    public static EntityType<ArcanaEnemy> of(EnemyType kind) {
        return TYPES.get(kind);
    }

    public static void init() {
        ((RangedAttributeAccessor) Attributes.MAX_HEALTH.value()).arcana$setMaxValue(MOST_HEALTH);
        for (EnemyType kind : EnemyType.values()) {
            EntityType<ArcanaEnemy> type = register(kind);
            TYPES.put(kind, type);
            EnemyStats stats = kind.stats();
            FabricDefaultAttributeRegistry.register(type, Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, stats.maxHealth())
                    .add(Attributes.MOVEMENT_SPEED, movementSpeed(stats.speed()))
                    .add(Attributes.FOLLOW_RANGE, stats.sightRange() * 1.25)
                    .add(Attributes.BURNING_TIME, PlayerRules.BURNING_TIME)
                    .add(Attributes.KNOCKBACK_RESISTANCE, kind.rooted() || kind.burrow() != null || kind == EnemyType.WROTH_KEEPER ? 1.0 : stats.maxHealth() >= 50 ? 0.5 : 0.0));
            EGGS.put(kind, egg(kind, type));
        }
        FabricDefaultAttributeRegistry.register(DEEPWRIGHT, Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Deepwright.SHARES)
                .add(Attributes.FOLLOW_RANGE, 128.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0));
        CreativeModeTabEvents.modifyOutputEvent(EGG_TAB).register(output -> EGGS.values().forEach(output::accept));
    }

    private static EntityType<ArcanaEnemy> register(EnemyType kind) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ArcanaBestiary.id(kind.id()));
        EntityType.Builder<ArcanaEnemy> builder = EntityType.Builder.<ArcanaEnemy>of(
                (type, level) -> new ArcanaEnemy(type, level, kind), MobCategory.MONSTER);
        switch (kind) {
            case SHAMBLER -> builder.sized(0.6f, 1.9f).eyeHeight(1.65f);
            case SKITTERLING -> builder.sized(0.7f, 0.5f).eyeHeight(0.32f);
            case SAPPER -> builder.sized(0.55f, 1.6f).eyeHeight(1.35f);
            case SCATTERGUNNER -> builder.sized(0.6f, 1.9f).eyeHeight(1.65f);
            case CINDER_ADEPT -> builder.sized(0.75f, 2.25f).eyeHeight(1.95f);
            case BLIGHT_BLOAT, CAUSTIC_BLOAT -> builder.sized(0.75f, 1.0f).eyeHeight(0.7f);
            case GNAWER -> builder.sized(0.55f, 0.45f).eyeHeight(0.3f);
            case DUSKWING -> builder.sized(0.6f, 0.7f).eyeHeight(0.45f);
            case CINDERFLY -> builder.sized(0.6f, 0.55f).eyeHeight(0.35f);
            case BROOD_BLOAT -> builder.sized(1.6f, 1.95f).eyeHeight(1.4f);
            case SCORCHSKULL -> builder.sized(0.7f, 0.75f).eyeHeight(0.4f);
            case GLOAMWING -> builder.sized(1.15f, 1.3f).eyeHeight(0.85f);
            case KILNWASP -> builder.sized(1.0f, 0.95f).eyeHeight(0.6f);
            case SQUIB -> builder.sized(0.5f, 1.15f).eyeHeight(0.95f);
            case RIMESKULL -> builder.sized(0.7f, 0.75f).eyeHeight(0.4f);
            case LONGSHOT -> builder.sized(0.6f, 1.9f).eyeHeight(1.65f);
            case RATTLER, LOBBER -> builder.sized(0.6f, 1.7f).eyeHeight(1.45f);
            case STORM_ADEPT -> builder.sized(0.75f, 2.25f).eyeHeight(1.95f);
            case CRAGBACK -> builder.sized(1.1f, 2.7f).eyeHeight(2.3f);
            case MIREFLY -> builder.sized(0.75f, 0.7f).eyeHeight(0.42f);
            case THORNBELL -> builder.sized(0.8f, 1.5f).eyeHeight(1.1f);
            case PYREBEARER -> builder.sized(0.8f, 2.25f).eyeHeight(1.95f);
            case GRAVEGNAW -> builder.sized(0.7f, 0.65f).eyeHeight(0.35f);
            case WARCALLER, TORCHFRAME -> builder.sized(0.65f, 1.95f).eyeHeight(1.7f);
            case MENDER -> builder.sized(0.6f, 1.7f).eyeHeight(1.45f);
            case TREADHULK -> builder.sized(1.4f, 1.3f).eyeHeight(1.0f);
            case FROST_ADEPT -> builder.sized(0.75f, 2.25f).eyeHeight(1.95f);
            case GRITWORM -> builder.sized(0.5f, 0.5f).eyeHeight(0.25f);
            case DELVEWORM -> builder.sized(1.1f, 1.1f).eyeHeight(0.55f);
            case GORGEWORM -> builder.sized(1.9f, 1.9f).eyeHeight(0.95f);
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> builder.sized(0.7f, 0.9f).eyeHeight(0.75f);
            case PADDLER -> builder.sized(0.45f, 0.6f).eyeHeight(0.52f);
            case COBBLING -> builder.sized(0.4f, 0.4f).eyeHeight(0.2f);
            case STAFFWRAITH -> builder.sized(0.5f, 1.0f).eyeHeight(0.6f);
            case HEXER -> builder.sized(0.7f, 1.95f).eyeHeight(1.7f);
            case STOKER -> builder.sized(0.6f, 1.75f).eyeHeight(1.5f);
            case WRIGHTLING -> builder.sized(0.8f, 0.8f).eyeHeight(0.4f);
            case KEEPER -> builder.sized(0.75f, 2.2f).eyeHeight(1.9f);
            case WROTH_KEEPER -> builder.sized(1.05f, 3.2f).eyeHeight(2.75f);
            case BREWER -> builder.sized(0.6f, 1.8f).eyeHeight(1.5f);
        }
        if (kind.stats().resistances().factor(DamageType.FIRE) == 0.0) {
            builder.fireImmune();
        }
        // Three chunks more than it can see, so nobody is shot by something that has not appeared yet.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                builder.noLootTable().clientTrackingRange(6).updateInterval(2).build(key));
    }

    /**
     * Minecraft's walking speed attribute for a pace of ours, where 1 is a player's walk: a mob on the ground ends up at
     * attribute² / 0.454 blocks a tick, and a player walks 0.216.
     */
    static double movementSpeed(double pace) {
        return Math.sqrt(0.098 * pace);
    }

    private static Item egg(EnemyType kind, EntityType<ArcanaEnemy> type) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArcanaBestiary.id(kind.id() + "_spawn_egg"));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new SpawnEggItem(new Item.Properties().spawns(type).setId(key)));
    }
}
