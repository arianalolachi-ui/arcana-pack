package dev.arcana.staves.client;

import dev.arcana.staves.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;

/**
 * What falls off a staff's crystal: mostly tiny soft specks of light, now and then a brighter four-pointed star. Each
 * twinkles, shrinking and growing at its own pace, and sinks in a slight curve while it fades. At the end it shrinks
 * away to nothing. The size is worked out per frame, so it changes smoothly.
 */
public final class StaffStarParticle extends SingleQuadParticle {

    private static final int FULL_BRIGHT = 0xF000F0;
    /** One in this many is a star. */
    private static final int STARS = 6;
    /** The size at the bottom of a twinkle, as a share of the full one. */
    private static final float DIM = 0.25f;
    /** Parts of its life in which it appears, and in which it shrinks away. */
    private static final float APPEAR = 0.12f, VANISH = 0.4f;
    /** How far a star's colour is lightened, so it stands out among the specks. */
    private static final float STAR_WHITE = 0.45f;

    private final float fullSize;
    private final float rate, phase;
    /** The turn of its sideways drift, per tick. */
    private final double cos, sin;

    private StaffStarParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                              ColorParticleOption colour, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        boolean star = random.nextInt(STARS) == 0;
        setSprite(sprites.get(star ? 1 : 0, 1));
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = 0.03f + random.nextFloat() * 0.03f;
        this.friction = 0.93f;
        this.hasPhysics = false;
        this.lifetime = 20 + random.nextInt(14);
        this.fullSize = star ? 0.030f + random.nextFloat() * 0.010f : 0.015f + random.nextFloat() * 0.009f;
        this.rate = 0.5f + random.nextFloat() * 0.6f; // a twinkle every 6 to 12 ticks
        this.phase = random.nextFloat() * 6.28f;
        double turn = (random.nextBoolean() ? 1 : -1) * (0.08 + random.nextDouble() * 0.10);
        this.cos = Math.cos(turn);
        this.sin = Math.sin(turn);
        float white = star ? STAR_WHITE : 0f;
        setColor(lighten(colour.getRed(), white), lighten(colour.getGreen(), white), lighten(colour.getBlue(), white));
    }

    private static float lighten(float c, float white) {
        return c + (1f - c) * white;
    }

    @Override
    public void tick() {
        super.tick();
        double x = xd;
        xd = x * cos - zd * sin;
        zd = x * sin + zd * cos;
        setAlpha(1f - 0.6f * age / lifetime);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = age + partialTick;
        float life = Math.min(1f, t / lifetime);
        float wave = 0.5f + 0.5f * (float) Math.sin(t * rate + phase);
        float there = smooth(life / APPEAR) * smooth((1f - life) / VANISH);
        return fullSize * (DIM + (1f - DIM) * wave) * there;
    }

    private static float smooth(float t) {
        float c = Math.min(1f, t);
        return c * c * (3f - 2f * c);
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
        ParticleProviderRegistry.getInstance().register(ModParticles.STAFF_STAR,
                sprites -> (options, level, x, y, z, dx, dy, dz, random) ->
                        new StaffStarParticle(level, x, y, z, dx, dy, dz, options, sprites));
    }
}
