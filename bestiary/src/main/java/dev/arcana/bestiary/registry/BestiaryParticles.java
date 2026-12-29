package dev.arcana.bestiary.registry;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.EnemyShot;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** One particle type per enemy shot, which gives each its picture (assets/arcana_bestiary/particles). */
public final class BestiaryParticles {

    private static final Map<EnemyShot, SimpleParticleType> SHOTS = new EnumMap<>(EnemyShot.class);

    private BestiaryParticles() {
    }

    public static void init() {
        for (EnemyShot shot : EnemyShot.values()) {
            SHOTS.put(shot, Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                    ArcanaBestiary.id("shot_" + shot.name().toLowerCase(Locale.ROOT)), FabricParticleTypes.simple(true)));
        }
    }

    public static SimpleParticleType of(EnemyShot shot) {
        return SHOTS.get(shot);
    }
}
