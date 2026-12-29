package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.engine.WardRules;
import dev.arcana.perks.registry.PerkEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The companion of the Famished Spirit perk: it swallows an enemy shot that comes near it, then needs a while. */
public final class FamishedSpirit extends Companion {

    private static final Map<ServerPlayer, List<FamishedSpirit>> SPIRITS = new WeakHashMap<>();

    private int hungryAt;

    public FamishedSpirit(EntityType<? extends FamishedSpirit> type, Level level) {
        super(type, level);
    }

    public static void keepCompany(ServerPlayer player) {
        keep(SPIRITS, player, Perks.FAMISHED_SPIRIT, level -> new FamishedSpirit(PerkEntities.FAMISHED, level));
    }

    public static List<FamishedSpirit> of(ServerPlayer player) {
        return SPIRITS.getOrDefault(player, List.of()).stream().filter(s -> !s.isRemoved()).toList();
    }

    public boolean isHungry(int now) {
        return now >= hungryAt;
    }

    /** It darts to the shot and swallows it. */
    public void eat(Vec3 at, int now) {
        hungryAt = now + WardRules.MEAL_WAIT;
        setPos(at);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.02);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.8F, 1.5F);
        }
    }
}
