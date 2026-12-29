package dev.arcana.staves.cast;

import dev.arcana.staves.ArcanaStaves;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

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

    static DamageSource blast(ServerLevel level, Entity caster) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BLAST),
                caster, caster);
    }
}
