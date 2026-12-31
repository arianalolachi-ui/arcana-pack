package dev.arcana.bestiary.client;

import net.minecraft.world.phys.Vec3;
import dev.arcana.bestiary.engine.Attack;
import dev.arcana.bestiary.engine.EnemyType;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** What the models need to know about an enemy to pose it. */
public class EnemyRenderState extends HumanoidRenderState {
    public EnemyType kind = EnemyType.SHAMBLER;
    /** It is after someone. */
    public boolean roused;
    /** The attack it is busy with, or null, and how many ticks ago that began. */
    public Attack attack;
    public float attackAge;

    /** Which of a guardian's shields are up, one bit each. */
    public int shields;

    /** A worm's body: where the middle of each part is, seen from its feet; the way its head points; how big it is drawn. */
    public Vec3[] parts = {};
    public Vec3 heading = Vec3.ZERO;
    public float size = 1.0f;

    /** Nothing else ever gets into its hand. */
    boolean hasStaff() {
        return !getMainHandItemStack().isEmpty();
    }

    /** 0 to 1 over the wind-up of the attack. */
    float windup() {
        return attack == null ? 0.0f : Math.clamp(attackAge / attack.windupTicks(), 0.0f, 1.0f);
    }

    /** 0 until the attack lands, then up to 1 over the rest of it. */
    float after() {
        return attack == null ? 0.0f
                : Math.clamp((attackAge - attack.windupTicks()) / (attack.holdTicks() - attack.windupTicks()), 0.0f, 1.0f);
    }
}
