package dev.arcana.bestiary.api;

import dev.arcana.bestiary.engine.EnemyShot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** An enemy's shot in the air, for a mod that changes its way ({@code combat/Shots.near}); the perks mod does. */
public interface AirShot {

    EnemyShot kind();

    /** Who fired it: an enemy, or a player who sent it back. */
    Entity shooter();

    Vec3 pos();

    /** In blocks per tick. */
    Vec3 velocity();

    void redirect(Vec3 pos, Vec3 velocity);

    /** Takes it out of the air without a blast. */
    void stop();
}
