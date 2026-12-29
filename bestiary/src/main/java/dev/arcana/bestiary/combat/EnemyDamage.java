package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.DamageType;
import dev.arcana.bestiary.engine.EnemyShot;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/**
 * The damage types of enemies (data/arcana_bestiary/damage_type). They are not Minecraft's, so their numbers are in our
 * points (health/HitRules), and they are the same on every difficulty. Tags say which one is a projectile, fire or an
 * explosion.
 */
public final class EnemyDamage {

    /** A blow or a lunge. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> BLOW = key("enemy_blow");
    /** A shot that hit. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> SHOT = key("enemy_shot");
    /** A shot that hit and burned. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> FIRE = key("enemy_fire");
    /** The explosion of a shot. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> BLAST = key("enemy_blast");
    /** Water on something made of fire. */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> WET = key("wet");

    /** Damage from an enemy's shot, for whoever wants to know which one it was (perks). */
    public static final class FromShot extends DamageSource {
        private final EnemyShot shot;

        private FromShot(Holder<net.minecraft.world.damagesource.DamageType> type, Entity shooter, EnemyShot shot) {
            super(type, shooter, shooter);
            this.shot = shot;
        }

        public EnemyShot shot() {
            return shot;
        }

        /** Shots are not a hand-to-hand attack, though Minecraft sees no projectile entity here. */
        @Override
        public boolean isDirect() {
            return false;
        }
    }

    private EnemyDamage() {
    }

    public static DamageSource blow(ServerLevel level, Entity attacker) {
        return new DamageSource(type(level, BLOW), attacker);
    }

    public static DamageSource hit(ServerLevel level, Entity shooter, EnemyShot shot) {
        return new FromShot(type(level, shot.hit().type() == DamageType.FIRE ? FIRE : SHOT), shooter, shot);
    }

    public static DamageSource blast(ServerLevel level, Entity shooter, EnemyShot shot) {
        return new FromShot(type(level, BLAST), shooter, shot);
    }

    public static DamageSource wet(ServerLevel level) {
        return new DamageSource(type(level, WET));
    }

    private static Holder<net.minecraft.world.damagesource.DamageType> type(ServerLevel level,
            ResourceKey<net.minecraft.world.damagesource.DamageType> key) {
        return level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
    }

    private static ResourceKey<net.minecraft.world.damagesource.DamageType> key(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaBestiary.id(path));
    }
}
