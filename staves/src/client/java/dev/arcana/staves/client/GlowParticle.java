package dev.arcana.staves.client;

import dev.arcana.staves.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;

/** The soft light most bolts are drawn with (registry/ModParticles.GLOW): drifts, shrinks and fades, always bright. */
public final class GlowParticle extends SingleQuadParticle {

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final double DRAG = 0.88;

    private final float size;

    private GlowParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                         ColorParticleOption colour, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = 0;
        this.hasPhysics = false;
        this.lifetime = 7 + level.getRandom().nextInt(5);
        this.size = colour.getAlpha() * ModParticles.MAX_GLOW * (0.85f + level.getRandom().nextFloat() * 0.3f);
        this.quadSize = size;
        setColor(colour.getRed(), colour.getGreen(), colour.getBlue());
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        float left = 1.0f - age / (float) (lifetime + 1);
        quadSize = size * (0.35f + 0.65f * left);
        setAlpha(Math.min(1.0f, left * 1.4f));
        move(xd, yd, zd);
        xd *= DRAG;
        yd *= DRAG;
        zd *= DRAG;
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
        ParticleProviderRegistry.getInstance().register(ModParticles.GLOW,
                sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                        new GlowParticle(level, x, y, z, dx, dy, dz, options, sprites));
    }
}
