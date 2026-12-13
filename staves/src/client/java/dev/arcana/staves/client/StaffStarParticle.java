package dev.arcana.staves.client;

import dev.arcana.staves.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;

/**
 * A tiny star falling off a staff's crystal: it glows, twinkles through three frames (small, large, small), drifts
 * down slowly while slowing sideways, and fades out over its last third.
 */
public final class StaffStarParticle extends SingleQuadParticle {

    private static final int FULL_BRIGHT = 0xF000F0;

    private final SpriteSet sprites;
    private final float twinkleRate;
    private final float twinklePhase;
    private final float baseSize;

    private StaffStarParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                              ColorParticleOption colour, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = 0.06f;
        this.friction = 0.9f;
        this.hasPhysics = false;
        this.lifetime = 18 + random.nextInt(14);
        this.baseSize = 0.03f + random.nextFloat() * 0.025f;
        this.quadSize = baseSize;
        this.twinkleRate = 0.45f + random.nextFloat() * 0.3f;
        this.twinklePhase = random.nextFloat() * 6.28f;
        setColor(colour.getRed(), colour.getGreen(), colour.getBlue());
        setAlpha(1.0f);
        twinkle();
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            twinkle();
            float left = 1f - age / (float) lifetime;
            setAlpha(Math.min(1f, left * 3f));
        }
    }

    private void twinkle() {
        float s = (float) Math.sin(age * twinkleRate + twinklePhase); // -1..1
        int frame = s > 0.55f ? 2 : s > -0.2f ? 1 : 0;
        setSprite(sprites.get(frame, 2));
        quadSize = baseSize * (0.8f + 0.35f * Math.max(0f, s));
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
