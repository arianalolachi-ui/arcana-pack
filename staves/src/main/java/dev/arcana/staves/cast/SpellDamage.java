package dev.arcana.staves.cast;

import dev.arcana.staves.ArcanaStaves;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Damage types of our own (data/arcana_staves/damage_type). */
final class SpellDamage {

    /**
     * A spell's explosion. The same as the magic damage a bolt's hit does, except that it counts as an explosion
     * (the vanilla is_explosion tag), so that whatever protects against explosions can tell.
     */
    private static final ResourceKey<DamageType> BLAST =
            ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaStaves.id("spell_blast"));

    private SpellDamage() {
    }

    /**
     * Hurts a creature by the whole amount. Minecraft lets a creature that was just hit ignore weaker hits for half a
     * second, so of three bolts at once two did nothing; Noita's creatures have no such protection. Players keep it.
     */
    static void hit(ServerLevel level, LivingEntity who, DamageSource source, float amount) {
        unprotect(who);
        who.hurtServer(level, source, amount);
    }

    /** For a hit that the game itself deals next, as a blast's is. */
    static void unprotect(Entity who) {
        if (who instanceof LivingEntity living && !(who instanceof Player)) {
            living.damageCooldownTime = 0;
        }
    }

    static DamageSource blast(ServerLevel level, Entity caster) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BLAST),
                caster, caster);
    }
}
