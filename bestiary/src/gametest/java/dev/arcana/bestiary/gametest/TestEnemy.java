package dev.arcana.bestiary.gametest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Stands in for an enemy of our own: a mob whose type is not registered under {@code minecraft:}. */
public class TestEnemy implements ModInitializer {
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath("arcana_bestiary_gametest", "test_enemy"));
    public static final EntityType<Zombie> TYPE =
            EntityType.Builder.<Zombie>of(Zombie::new, MobCategory.MONSTER).sized(0.6f, 1.95f).build(KEY);

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY, TYPE);
        FabricDefaultAttributeRegistry.register(TYPE, Zombie.createAttributes());
    }
}
