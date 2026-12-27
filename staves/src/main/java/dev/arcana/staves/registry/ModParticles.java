package dev.arcana.staves.registry;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Particle types. Registered on both sides (the registry is synced); drawn by the client (client/StaffStarParticle). */
public final class ModParticles {

    /** A tiny twinkling star that drifts down off a staff's crystal, tinted with the crystal's colour. */
    public static final ParticleType<ColorParticleOption> STAFF_STAR = FabricParticleTypes.complex(
            type -> ColorParticleOption.codec(type), type -> ColorParticleOption.streamCodec(type));

    /** A dot of the aim preview's dotted path (lives two ticks; respawned every tick while aiming). */
    public static final ParticleType<ColorParticleOption> AIM_DOT = FabricParticleTypes.complex(
            type -> ColorParticleOption.codec(type), type -> ColorParticleOption.streamCodec(type));

    /** The ring marking where the aimed spell would hit. */
    public static final ParticleType<ColorParticleOption> AIM_MARK = FabricParticleTypes.complex(
            type -> ColorParticleOption.codec(type), type -> ColorParticleOption.streamCodec(type));

    private ModParticles() {
    }

    public static void init() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ArcanaStaves.id("staff_star"), STAFF_STAR);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ArcanaStaves.id("aim_dot"), AIM_DOT);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ArcanaStaves.id("aim_mark"), AIM_MARK);
    }
}
