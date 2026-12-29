package dev.arcana.bestiary.entity;

import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** How each enemy sounds, for now with Minecraft's own sounds at another pitch, and the colour it bleeds. */
final class EnemySounds {

    private EnemySounds() {
    }

    static SoundEvent ambient(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.HUSK_AMBIENT;
            case SKITTERLING -> SoundEvents.SILVERFISH_AMBIENT;
            case SAPPER -> SoundEvents.PILLAGER_AMBIENT;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_AMBIENT;
            case CINDER_ADEPT -> SoundEvents.BLAZE_AMBIENT;
        };
    }

    /** It has just become aware of someone. */
    static SoundEvent notice(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.ZOMBIE_AMBIENT;
            case SKITTERLING -> SoundEvents.SPIDER_AMBIENT;
            case SAPPER -> SoundEvents.PILLAGER_CELEBRATE;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_CELEBRATE;
            case CINDER_ADEPT -> SoundEvents.EVOKER_PREPARE_ATTACK;
        };
    }

    static SoundEvent hurt(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.HUSK_HURT;
            case SKITTERLING -> SoundEvents.SILVERFISH_HURT;
            case SAPPER -> SoundEvents.PILLAGER_HURT;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_HURT;
            case CINDER_ADEPT -> SoundEvents.BLAZE_HURT;
        };
    }

    static SoundEvent death(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.HUSK_DEATH;
            case SKITTERLING -> SoundEvents.SILVERFISH_DEATH;
            case SAPPER -> SoundEvents.PILLAGER_DEATH;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_DEATH;
            case CINDER_ADEPT -> SoundEvents.BLAZE_DEATH;
        };
    }

    static SoundEvent blow(EnemyType kind) {
        return kind == EnemyType.SKITTERLING ? SoundEvents.SPIDER_HURT : SoundEvents.PLAYER_ATTACK_SWEEP;
    }

    static float pitch(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> 0.8f;
            case SKITTERLING -> 1.3f;
            case SAPPER -> 1.35f;
            case SCATTERGUNNER -> 0.9f;
            case CINDER_ADEPT -> 0.75f;
        };
    }

    static SoundEvent fire(EnemyShot shot) {
        return switch (shot) {
            case BOMB -> SoundEvents.SNOWBALL_THROW;
            case PELLET -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;
            case FIREBALL -> SoundEvents.FIRECHARGE_USE;
        };
    }

    static float firePitch(EnemyShot shot, float roll) {
        return switch (shot) {
            case BOMB -> 0.6f;
            case PELLET -> 1.2f;
            case FIREBALL -> 1.0f;
        } + roll * 0.15f;
    }

    static int blood(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> 0x7A1420;
            case SKITTERLING -> 0x6FA03A;
            case SAPPER, SCATTERGUNNER -> 0xA01822;
            case CINDER_ADEPT -> 0xFF8A2A;
        };
    }
}
