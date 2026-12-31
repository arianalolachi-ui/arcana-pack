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
            case BROOD_BLOAT -> SoundEvents.SLIME_SQUISH;
            case SCORCHSKULL -> SoundEvents.BLAZE_BURN;
            case GLOAMWING -> SoundEvents.PHANTOM_AMBIENT;
            case KILNWASP -> SoundEvents.BEE_LOOP;
            case SQUIB -> SoundEvents.PILLAGER_AMBIENT;
            case RIMESKULL -> SoundEvents.STRAY_AMBIENT;
            case LONGSHOT -> SoundEvents.VINDICATOR_AMBIENT;
            case RATTLER -> SoundEvents.PILLAGER_AMBIENT;
            case LOBBER -> SoundEvents.PILLAGER_AMBIENT;
            case STORM_ADEPT -> SoundEvents.EVOKER_AMBIENT;
            case CRAGBACK -> SoundEvents.RAVAGER_AMBIENT;
            case MIREFLY -> SoundEvents.BEE_LOOP;
            case THORNBELL -> SoundEvents.SLIME_SQUISH;
            case PYREBEARER -> SoundEvents.HUSK_AMBIENT;
            case GRAVEGNAW -> SoundEvents.SKELETON_AMBIENT;
            case WARCALLER -> SoundEvents.PILLAGER_AMBIENT;
            case MENDER -> SoundEvents.VILLAGER_AMBIENT;
            case TREADHULK -> SoundEvents.IRON_GOLEM_STEP;
            case TORCHFRAME -> SoundEvents.IRON_GOLEM_STEP;
            case FROST_ADEPT -> SoundEvents.EVOKER_AMBIENT;
            case GRITWORM -> SoundEvents.SILVERFISH_AMBIENT;
            case DELVEWORM -> SoundEvents.SNIFFER_DIGGING;
            case GORGEWORM -> SoundEvents.SNIFFER_DIGGING;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> SoundEvents.SHEEP_AMBIENT;
            case PADDLER -> SoundEvents.PARROT_AMBIENT;
            case COBBLING -> SoundEvents.POINTED_DRIPSTONE_LAND;
            case STAFFWRAITH -> SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
            case HEXER -> SoundEvents.WITCH_AMBIENT;
            case STOKER -> SoundEvents.PILLAGER_AMBIENT;
            case BREWER -> SoundEvents.WITCH_AMBIENT;
            case WRIGHTLING -> SoundEvents.COPPER_BULB_TURN_ON;
            case KEEPER -> SoundEvents.ILLUSIONER_AMBIENT;
            case WROTH_KEEPER -> SoundEvents.WITHER_AMBIENT;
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
            case BROOD_BLOAT -> SoundEvents.PUFFER_FISH_BLOW_UP;
            case SCORCHSKULL -> SoundEvents.BLAZE_AMBIENT;
            case GLOAMWING -> SoundEvents.PHANTOM_SWOOP;
            case KILNWASP -> SoundEvents.BEE_LOOP_AGGRESSIVE;
            case SQUIB -> SoundEvents.PILLAGER_CELEBRATE;
            case RIMESKULL -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case LONGSHOT -> SoundEvents.VINDICATOR_CELEBRATE;
            case RATTLER -> SoundEvents.PILLAGER_CELEBRATE;
            case LOBBER -> SoundEvents.PILLAGER_CELEBRATE;
            case STORM_ADEPT -> SoundEvents.EVOKER_PREPARE_SUMMON;
            case CRAGBACK -> SoundEvents.RAVAGER_ROAR;
            case MIREFLY -> SoundEvents.BEE_LOOP_AGGRESSIVE;
            case THORNBELL -> SoundEvents.PUFFER_FISH_BLOW_UP;
            case PYREBEARER -> SoundEvents.ZOMBIE_AMBIENT;
            case GRAVEGNAW -> SoundEvents.PHANTOM_SWOOP;
            case WARCALLER -> SoundEvents.PILLAGER_CELEBRATE;
            case MENDER -> SoundEvents.VILLAGER_YES;
            case TREADHULK -> SoundEvents.IRON_GOLEM_REPAIR;
            case TORCHFRAME -> SoundEvents.FLINTANDSTEEL_USE;
            case FROST_ADEPT -> SoundEvents.EVOKER_PREPARE_WOLOLO;
            case GRITWORM -> SoundEvents.SILVERFISH_STEP;
            case DELVEWORM -> SoundEvents.WARDEN_ROAR;
            case GORGEWORM -> SoundEvents.WARDEN_ROAR;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> SoundEvents.SHEEP_AMBIENT;
            case PADDLER -> SoundEvents.PARROT_AMBIENT;
            case COBBLING -> SoundEvents.POINTED_DRIPSTONE_LAND;
            case STAFFWRAITH -> SoundEvents.VEX_CHARGE;
            case HEXER -> SoundEvents.EVOKER_PREPARE_SUMMON;
            case STOKER -> SoundEvents.PILLAGER_CELEBRATE;
            case BREWER -> SoundEvents.WITCH_CELEBRATE;
            case WRIGHTLING -> SoundEvents.VEX_CHARGE;
            case KEEPER -> SoundEvents.ILLUSIONER_PREPARE_MIRROR;
            case WROTH_KEEPER -> SoundEvents.WITHER_SPAWN;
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
            case BROOD_BLOAT -> SoundEvents.SLIME_HURT;
            case SCORCHSKULL -> SoundEvents.SKELETON_HURT;
            case GLOAMWING -> SoundEvents.PHANTOM_HURT;
            case KILNWASP -> SoundEvents.BEE_HURT;
            case SQUIB -> SoundEvents.PILLAGER_HURT;
            case RIMESKULL -> SoundEvents.STRAY_HURT;
            case LONGSHOT -> SoundEvents.VINDICATOR_HURT;
            case RATTLER -> SoundEvents.PILLAGER_HURT;
            case LOBBER -> SoundEvents.PILLAGER_HURT;
            case STORM_ADEPT -> SoundEvents.EVOKER_HURT;
            case CRAGBACK -> SoundEvents.RAVAGER_HURT;
            case MIREFLY -> SoundEvents.BEE_HURT;
            case THORNBELL -> SoundEvents.SLIME_HURT;
            case PYREBEARER -> SoundEvents.HUSK_HURT;
            case GRAVEGNAW -> SoundEvents.SKELETON_HURT;
            case WARCALLER -> SoundEvents.PILLAGER_HURT;
            case MENDER -> SoundEvents.VILLAGER_HURT;
            case TREADHULK -> SoundEvents.IRON_GOLEM_HURT;
            case TORCHFRAME -> SoundEvents.IRON_GOLEM_HURT;
            case FROST_ADEPT -> SoundEvents.EVOKER_HURT;
            case GRITWORM -> SoundEvents.SILVERFISH_HURT;
            case DELVEWORM -> SoundEvents.RAVAGER_HURT;
            case GORGEWORM -> SoundEvents.RAVAGER_HURT;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> SoundEvents.SHEEP_HURT;
            case PADDLER -> SoundEvents.PARROT_HURT;
            case COBBLING -> SoundEvents.POINTED_DRIPSTONE_LAND;
            case STAFFWRAITH -> SoundEvents.VEX_HURT;
            case HEXER -> SoundEvents.WITCH_HURT;
            case STOKER -> SoundEvents.PILLAGER_HURT;
            case BREWER -> SoundEvents.WITCH_HURT;
            case WRIGHTLING -> SoundEvents.VEX_HURT;
            case KEEPER -> SoundEvents.ILLUSIONER_HURT;
            case WROTH_KEEPER -> SoundEvents.WITHER_HURT;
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
            case BROOD_BLOAT -> SoundEvents.SLIME_DEATH;
            case SCORCHSKULL -> SoundEvents.SKELETON_DEATH;
            case GLOAMWING -> SoundEvents.PHANTOM_DEATH;
            case KILNWASP -> SoundEvents.BEE_DEATH;
            case SQUIB -> SoundEvents.PILLAGER_DEATH;
            case RIMESKULL -> SoundEvents.STRAY_DEATH;
            case LONGSHOT -> SoundEvents.VINDICATOR_DEATH;
            case RATTLER -> SoundEvents.PILLAGER_DEATH;
            case LOBBER -> SoundEvents.PILLAGER_DEATH;
            case STORM_ADEPT -> SoundEvents.EVOKER_DEATH;
            case CRAGBACK -> SoundEvents.RAVAGER_DEATH;
            case MIREFLY -> SoundEvents.BEE_DEATH;
            case THORNBELL -> SoundEvents.SLIME_DEATH;
            case PYREBEARER -> SoundEvents.HUSK_DEATH;
            case GRAVEGNAW -> SoundEvents.SKELETON_DEATH;
            case WARCALLER -> SoundEvents.PILLAGER_DEATH;
            case MENDER -> SoundEvents.VILLAGER_DEATH;
            case TREADHULK -> SoundEvents.IRON_GOLEM_DEATH;
            case TORCHFRAME -> SoundEvents.IRON_GOLEM_DEATH;
            case FROST_ADEPT -> SoundEvents.EVOKER_DEATH;
            case GRITWORM -> SoundEvents.SILVERFISH_DEATH;
            case DELVEWORM -> SoundEvents.RAVAGER_DEATH;
            case GORGEWORM -> SoundEvents.RAVAGER_DEATH;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> SoundEvents.SHEEP_DEATH;
            case PADDLER -> SoundEvents.PARROT_DEATH;
            case COBBLING -> SoundEvents.POINTED_DRIPSTONE_LAND;
            case STAFFWRAITH -> SoundEvents.VEX_DEATH;
            case HEXER -> SoundEvents.WITCH_DEATH;
            case STOKER -> SoundEvents.PILLAGER_DEATH;
            case BREWER -> SoundEvents.WITCH_DEATH;
            case WRIGHTLING -> SoundEvents.VEX_DEATH;
            case KEEPER -> SoundEvents.ILLUSIONER_DEATH;
            case WROTH_KEEPER -> SoundEvents.WITHER_DEATH;
        };
    }

    static SoundEvent blow(EnemyType kind) {
        return switch (kind) {
            case SKITTERLING -> SoundEvents.SPIDER_HURT;
            case BLIGHT_BLOAT, CAUSTIC_BLOAT, BROOD_BLOAT -> SoundEvents.SLIME_ATTACK;
            case GNAWER -> SoundEvents.FOX_BITE;
            case DUSKWING, GLOAMWING, SCORCHSKULL, RIMESKULL, GRAVEGNAW -> SoundEvents.PHANTOM_BITE;
            case CINDERFLY, KILNWASP, MIREFLY -> SoundEvents.BEE_STING;
            case GRITWORM, DELVEWORM, GORGEWORM -> SoundEvents.FOX_BITE;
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
            case BROOD_BLOAT -> 0.5f;
            case SCORCHSKULL -> 0.8f;
            case GLOAMWING, KILNWASP -> 0.55f;
            case SQUIB -> 1.7f;
            case RIMESKULL -> 1.3f;
            case LONGSHOT -> 0.75f;
            case RATTLER -> 1.15f;
            case LOBBER -> 0.95f;
            case STORM_ADEPT -> 0.8f;
            case CRAGBACK -> 0.6f;
            case MIREFLY -> 1.0f;
            case THORNBELL -> 0.7f;
            case PYREBEARER -> 0.55f;
            case GRAVEGNAW -> 1.4f;
            case WARCALLER -> 0.65f;
            case MENDER -> 1.3f;
            case TREADHULK -> 0.6f;
            case TORCHFRAME, FROST_ADEPT -> 1.2f;
            case GRITWORM -> 0.7f;
            case DELVEWORM -> 0.6f;
            case GORGEWORM -> 0.35f;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE -> 1.1f;
            case PADDLER -> 0.7f;
            case COBBLING -> 1.4f;
            case STAFFWRAITH -> 0.9f;
            case HEXER -> 0.65f;
            case STOKER -> 0.8f;
            case BREWER -> 1.2f;
            case WRIGHTLING -> 0.8f;
            case KEEPER -> 0.6f;
            case WROTH_KEEPER -> 1.3f;
        };
    }

    static SoundEvent fire(EnemyShot shot) {
        return switch (shot) {
            case BOMB, GLITTERBOMB, GRENADE, BOULDER, SHELL, COCKTAIL, FLASK -> SoundEvents.SNOWBALL_THROW;
            case PELLET -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;
            case FIREBALL, EMBER, FLARE, FLAME -> SoundEvents.FIRECHARGE_USE;
            case SLUDGE, ACID, ACID_BURST, SEED -> SoundEvents.LLAMA_SPIT;
            case BROOD -> SoundEvents.PHANTOM_FLAP;
            case ICE_SHARD, FROST_BALL -> SoundEvents.PLAYER_HURT_FREEZE;
            case HEAL -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case CURSE -> SoundEvents.ILLUSIONER_CAST_SPELL;
            case RIFLE_ROUND -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;
            case SLUG -> SoundEvents.FIREWORK_ROCKET_BLAST;
            case STORM_ORB -> SoundEvents.TRIDENT_RIPTIDE_1.value();
            case WELD -> SoundEvents.FIRE_EXTINGUISH;
            case ORB, SLAM -> SoundEvents.EVOKER_CAST_SPELL;
            case BEAD, WROTH_BEAD, WROTH_SPLINTER -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case GRUDGE, WRATH -> SoundEvents.ILLUSIONER_CAST_SPELL;
            case EMBERFALL, SPOUT -> SoundEvents.BLAZE_SHOOT.value();
            case SEEKER, SPARKLET -> SoundEvents.TRIDENT_RIPTIDE_1.value();
        };
    }

    static float firePitch(EnemyShot shot, float roll) {
        return switch (shot) {
            case BOMB -> 0.6f;
            case PELLET -> 1.2f;
            case FIREBALL -> 1.0f;
            case SLUDGE -> 0.8f;
            case ACID, ACID_BURST -> 0.6f;
            case FLARE, BROOD -> 0.8f;
            case GLITTERBOMB -> 1.1f;
            case EMBER, ICE_SHARD, SLUG -> 1.6f;
            case RIFLE_ROUND, GRENADE, SHELL, FROST_BALL -> 0.75f;
            case HEAL -> 1.8f;
            case CURSE -> 0.7f;
            case COCKTAIL, FLASK -> 0.9f;
            case FLAME -> 0.6f;
            case BOULDER -> 0.4f;
            case SEED -> 1.3f;
            case STORM_ORB, SEEKER, SPARKLET -> 1.3f;
            case WELD -> 1.8f;
            case BEAD, WROTH_BEAD, WROTH_SPLINTER -> 0.7f;
            case GRUDGE -> 1.5f;
            case WRATH -> 0.9f;
            case ORB, SLAM, EMBERFALL, SPOUT -> 1.0f;
        } + roll * 0.15f;
    }

    static int blood(EnemyType kind) {
        return switch (kind) {
            case SHAMBLER -> 0x7A1420;
            case SKITTERLING -> 0x6FA03A;
            case SAPPER, SCATTERGUNNER, SQUIB, LONGSHOT, RATTLER, LOBBER -> 0xA01822;
            case CINDER_ADEPT, CINDERFLY, KILNWASP -> 0xFF8A2A;
            case BLIGHT_BLOAT -> 0x4FBF5A;
            case CAUSTIC_BLOAT, BROOD_BLOAT -> 0xB8E03A;
            case SCORCHSKULL -> 0x55505A;
            case GNAWER -> 0xA01822;
            case DUSKWING -> 0x8A3FB0;
            case GLOAMWING -> 0x6FC04A;
            case RIMESKULL -> 0xB8E8FF;
            case STORM_ADEPT -> 0x8CB8FF;
            case CRAGBACK -> 0x8A8E92;
            case MIREFLY, THORNBELL -> 0x6FC04A;
            case PYREBEARER -> 0x7A1420;
            case GRAVEGNAW -> 0xD8D0B8;
            case WARCALLER, MENDER -> 0xA01822;
            case TREADHULK, TORCHFRAME -> 0x2A2422;
            case FROST_ADEPT -> 0xB8E8FF;
            case GRITWORM, DELVEWORM, GORGEWORM -> 0xD8B030;
            case HEXER -> 0x4A6A3A;
            case STOKER, BREWER -> 0xA01822;
            case WRIGHTLING -> 0x7FD8FF;
            case COBBLING -> 0x8A8894;
            case FLEECELING, FLITTERFLEECE, BUZZFLEECE, PADDLER -> 0xA01822;
            case STAFFWRAITH -> 0xB0BAD6;
            case KEEPER, WROTH_KEEPER -> 0xE8E0D0;
        };
    }
}
