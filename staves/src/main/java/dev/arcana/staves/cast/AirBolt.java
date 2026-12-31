package dev.arcana.staves.cast;

import net.minecraft.world.phys.Vec3;

/** A staff's bolt in the air, for a mod that changes its way ({@link CastManager#near}); the perks mod does. */
public interface AirBolt {

    Vec3 pos();

    /** In blocks per tick. */
    Vec3 velocity();

    /** What it does to whoever it hits, without its blast. */
    double damage();

    void redirect(Vec3 pos, Vec3 velocity);

    /** Takes it out of the air: no blast, no payload. */
    void stop();
}
