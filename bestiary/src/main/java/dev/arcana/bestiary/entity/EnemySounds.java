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
            case BLIGHT_BLOAT -> SoundEvents.SLIME_SQUISH;
            case CAUSTIC_BLOAT -> SoundEvents.PUFFER_FISH_BLOW_OUT;
            case GNAWER -> SoundEvents.RABBIT_AMBIENT;
            case DUSKWING -> SoundEvents.BAT_AMBIENT;
            case CINDERFLY -> SoundEvents.BEE_LOOP;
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
            case BLIGHT_BLOAT -> SoundEvents.PUFFER_FISH_BLOW_UP;
            case CAUSTIC_BLOAT -> SoundEvents.PUFFER_FISH_BLOW_UP;
            case GNAWER -> SoundEvents.FOX_SCREECH;
            case DUSKWING -> SoundEvents.PHANTOM_SWOOP;
            case CINDERFLY -> SoundEvents.BEE_LOOP_AGGRESSIVE;
        };
    }

    static SoundEvent hurt(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.HUSK_HURT;
            case SKITTERLING -> SoundEvents.SILVERFISH_HURT;
            case SAPPER -> SoundEvents.PILLAGER_HURT;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_HURT;
            case CINDER_ADEPT -> SoundEvents.BLAZE_HURT;
            case BLIGHT_BLOAT -> SoundEvents.SLIME_HURT;
            case CAUSTIC_BLOAT -> SoundEvents.PUFFER_FISH_HURT;
            case GNAWER -> SoundEvents.RABBIT_HURT;
            case DUSKWING -> SoundEvents.BAT_HURT;
            case CINDERFLY -> SoundEvents.BEE_HURT;
        };
    }

    static SoundEvent death(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> SoundEvents.HUSK_DEATH;
            case SKITTERLING -> SoundEvents.SILVERFISH_DEATH;
            case SAPPER -> SoundEvents.PILLAGER_DEATH;
            case SCATTERGUNNER -> SoundEvents.VINDICATOR_DEATH;
            case CINDER_ADEPT -> SoundEvents.BLAZE_DEATH;
            case BLIGHT_BLOAT -> SoundEvents.SLIME_DEATH;
            case CAUSTIC_BLOAT -> SoundEvents.PUFFER_FISH_DEATH;
            case GNAWER -> SoundEvents.RABBIT_DEATH;
            case DUSKWING -> SoundEvents.BAT_DEATH;
            case CINDERFLY -> SoundEvents.BEE_DEATH;
        };
    }

    static SoundEvent blow(EnemyType kind) {
        return switch (kind) {
            case SKITTERLING -> SoundEvents.SPIDER_HURT;
            case BLIGHT_BLOAT, CAUSTIC_BLOAT -> SoundEvents.SLIME_ATTACK;
            case GNAWER -> SoundEvents.FOX_BITE;
            case DUSKWING -> SoundEvents.PHANTOM_BITE;
            case CINDERFLY -> SoundEvents.BEE_STING;
            default -> SoundEvents.PLAYER_ATTACK_SWEEP;
        };
    }

    static float pitch(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> 0.8f;
            case SKITTERLING -> 1.3f;
            case SAPPER -> 1.35f;
            case SCATTERGUNNER -> 0.9f;
            case CINDER_ADEPT -> 0.75f;
            case BLIGHT_BLOAT -> 1.1f;
            case CAUSTIC_BLOAT, CINDERFLY -> 0.8f;
            case GNAWER -> 0.6f;
            case DUSKWING -> 0.7f;
        };
    }

    static SoundEvent fire(EnemyShot shot) {
        return switch (shot) {
            case BOMB -> SoundEvents.SNOWBALL_THROW;
            case PELLET -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;
            case FIREBALL, EMBER -> SoundEvents.FIRECHARGE_USE;
            case SLUDGE, ACID -> SoundEvents.LLAMA_SPIT;
        };
    }

    static float firePitch(EnemyShot shot, float roll) {
        return switch (shot) {
            case BOMB -> 0.6f;
            case PELLET -> 1.2f;
            case FIREBALL -> 1.0f;
            case SLUDGE -> 0.8f;
            case ACID -> 0.6f;
            case EMBER -> 1.6f;
        } + roll * 0.15f;
    }

    static int blood(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> 0x7A1420;
            case SKITTERLING -> 0x6FA03A;
            case SAPPER, SCATTERGUNNER -> 0xA01822;
            case CINDER_ADEPT, CINDERFLY -> 0xFF8A2A;
            case BLIGHT_BLOAT -> 0x4FBF5A;
            case CAUSTIC_BLOAT -> 0xB8E03A;
            case GNAWER -> 0xA01822;
            case DUSKWING -> 0x8A3FB0;
        };
    }
}
