package dev.arcana.bestiary.health;

import dev.arcana.bestiary.engine.DamageType;
import dev.arcana.bestiary.engine.PlayerRules;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Reads Minecraft's damage sources the way the pack's health rules see them. */
public final class HitRules {

    private HitRules() {
    }

    /**
     * Whether a hit's number is already in our points: every damage type of a mod's own, and whatever a player deals (a
     * staff, a kick). The rest is Minecraft's and counts in half-hearts; so does a vanilla explosion a player set off.
     */
    public static boolean onOurScale(DamageSource source) {
        boolean minecrafts = source.typeHolder().unwrapKey()
                .map(key -> key.identifier().getNamespace().equals(Identifier.DEFAULT_NAMESPACE)).orElse(true);
        return !minecrafts || source.getEntity() instanceof Player && !source.is(DamageTypeTags.IS_EXPLOSION);
    }

    public static DamageType typeOf(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FALL)) {
            return DamageType.FALL;
        } else if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            return DamageType.EXPLOSION;
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            return DamageType.FIRE;
        } else if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            return DamageType.PROJECTILE;
        } else if (source.isDirect() && source.getEntity() instanceof LivingEntity) {
            return DamageType.MELEE;
        }
        return DamageType.OTHER;
    }

    /** What a hit takes from a player on the pack's rules. */
    public static float playerTakes(DamageSource source, float amount) {
        return (float) PlayerRules.damageTaken(typeOf(source), amount, !onOurScale(source));
    }
}
