package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Curse;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The curses creatures are under ({@link Curse}): they last 5 seconds from the last hit and are not saved. */
public final class Curses {
    private static final int LASTS = 100;
    private static final int WASTES_EVERY = 10;
    private static final float WASTES = 1.5f;
    private static final double MORE = 1.25;

    private static final Map<LivingEntity, Map<Curse, On>> CURSED = new HashMap<>();

    /** @param times how often it was laid on, for the one that adds up */
    private record On(long until, int times, UUID by) {
    }

    private Curses() {
    }

    static void lay(LivingEntity on, List<Curse> curses, Entity by) {
        if (curses.isEmpty() || !on.isAlive()) {
            return;
        }
        Map<Curse, On> now = CURSED.computeIfAbsent(on, k -> new HashMap<>());
        long until = on.level().getGameTime() + LASTS;
        for (Curse curse : curses) {
            On old = now.get(curse);
            now.put(curse, new On(until, old == null ? 1 : old.times() + 1, by.getUUID()));
        }
    }

    /** What damage of this sort is multiplied by. */
    public static double more(LivingEntity on, Curse sort) {
        return CURSED.getOrDefault(on, Map.of()).containsKey(sort) ? MORE : 1.0;
    }

    static void tick() {
        Iterator<Map.Entry<LivingEntity, Map<Curse, On>>> all = CURSED.entrySet().iterator();
        while (all.hasNext()) {
            Map.Entry<LivingEntity, Map<Curse, On>> entry = all.next();
            LivingEntity who = entry.getKey();
            if (!(who.level() instanceof ServerLevel level) || !who.isAlive() || who.isRemoved()) {
                all.remove();
                continue;
            }
            long now = level.getGameTime();
            entry.getValue().values().removeIf(on -> now >= on.until());
            On wasting = entry.getValue().get(Curse.WASTING);
            if (wasting != null && (wasting.until() - now) % WASTES_EVERY == 0) {
                Entity by = level.getEntity(wasting.by());
                SpellDamage.hit(level, who, level.damageSources().indirectMagic(by, by), WASTES * wasting.times());
            }
            if (entry.getValue().isEmpty()) {
                all.remove();
            } else if (now % 4 == 0) {
                level.sendParticles(ParticleTypes.WITCH, who.getX(), who.getY(0.7), who.getZ(), 1,
                        who.getBbWidth() / 2, who.getBbHeight() / 4, who.getBbWidth() / 2, 0.0);
            }
        }
    }

    static void clear() {
        CURSED.clear();
    }
}
