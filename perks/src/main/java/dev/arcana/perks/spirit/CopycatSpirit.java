package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The companion of the Copycat Spirit perk. Whenever its owner casts, it fires the plain form of a spell it remembers,
 * from where it is and the way they aim; then it picks up one of the spells they just cast.
 */
public final class CopycatSpirit extends Companion {

    /** Ticks it needs between two shots. */
    private static final int REST = 2;
    private static final Map<ServerPlayer, List<CopycatSpirit>> SPIRITS = new WeakHashMap<>();

    private SpellDef memory = Spells.SPARK_BOLT;
    private int lastShot = -REST;

    public CopycatSpirit(EntityType<? extends CopycatSpirit> type, Level level) {
        super(type, level);
    }

    /** Makes sure a player has as many spirits around them as copies of the perk. */
    public static void keepCompany(ServerPlayer player) {
        keep(SPIRITS, player, Perks.COPYCAT_SPIRIT, level -> new CopycatSpirit(PerkEntities.SPIRIT, level));
    }

    /** All of a player's spirits. */
    public static List<CopycatSpirit> of(ServerPlayer player) {
        return List.copyOf(SPIRITS.getOrDefault(player, List.of()));
    }

    /** The player cast: every spirit of theirs repeats what it remembers and takes note of this shot. */
    public static void repeatFor(ServerPlayer caster, List<Emission> shot, Vec3 aim) {
        for (CopycatSpirit spirit : of(caster)) {
            if (!spirit.isRemoved()) {
                spirit.repeat(shot, aim);
            }
        }
    }

    private void repeat(List<Emission> shot, Vec3 aim) {
        if (tickCount - lastShot >= REST) {
            lastShot = tickCount;
            CastManager.fireFrom(owner, position().add(0.0, SIZE / 2, 0.0), aim, memory);
        }
        List<SpellDef> seen = shot.stream().map(Emission::spell).filter(spell -> spell.bolt() != null).toList();
        if (!seen.isEmpty()) {
            memory = seen.get(random.nextInt(seen.size()));
        }
    }

    /** What it will fire next. */
    public SpellDef memory() {
        return memory;
    }
}
