package dev.arcana.perks.spirit;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * A walking mushroom that fights for the players (Sprouting Dead, Ooze Garden): slow and tough, and it throws itself at
 * what comes near. It thinks like a Skitterling.
 */
public final class Sprout extends ArcanaEnemy {

    private static final double HEALTH = 120.0;

    public Sprout(EntityType<? extends Sprout> type, Level level) {
        super(type, level, EnemyType.SKITTERLING);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }
}
