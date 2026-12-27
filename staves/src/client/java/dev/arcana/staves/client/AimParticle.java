package dev.arcana.staves.client;

import dev.arcana.staves.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;

/** A still, glowing dot (or hit ring) of the aim preview. Lives two ticks; AimPreview respawns it each tick. */
public final class AimParticle extends SingleQuadParticle {

    private static final int FULL_BRIGHT = 0xF000F0;

    private AimParticle(ClientLevel level, double x, double y, double z, ColorParticleOption colour, SpriteSet sprites,
                        float size) {
        super(level, x, y, z, sprites.first());
        this.xd = 0;
        this.yd = 0;
        this.zd = 0;
        this.gravity = 0;
        this.hasPhysics = false;
        this.lifetime = 2;
        this.quadSize = size;
        setColor(colour.getRed(), colour.getGreen(), colour.getBlue());
        setAlpha(colour.getAlpha());
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Override
    public int getLightCoords(float partialTick) {
        return FULL_BRIGHT;
    }

    public static void init() {
        ParticleProviderRegistry.getInstance().register(ModParticles.AIM_DOT,
                sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                        new AimParticle(level, x, y, z, options, sprites, 0.05f));
        ParticleProviderRegistry.getInstance().register(ModParticles.AIM_MARK,
                sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                        new AimParticle(level, x, y, z, options, sprites, 0.3f));
    }
}
