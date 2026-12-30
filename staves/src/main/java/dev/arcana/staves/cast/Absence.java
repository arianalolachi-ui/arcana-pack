package dev.arcana.staves.cast;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Who is out of this world for a moment: nobody sees them and nothing hurts them. Kept up tick by tick by a spell. */
final class Absence {

    private static final Map<Entity, Boolean> WAS_UNSEEN = new WeakHashMap<>();
    private static final Set<Entity> KEPT = new HashSet<>();

    private Absence() {
    }

    static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !isAway(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    static boolean isAway(LivingEntity who) {
        return WAS_UNSEEN.containsKey(who);
    }

    static void keep(ServerLevel level, Entity who) {
        if (KEPT.add(who) && !WAS_UNSEEN.containsKey(who)) {
            WAS_UNSEEN.put(who, who.isInvisible());
            puff(level, who);
        }
        who.setInvisible(true);
    }

    /** After the bolts of this tick: whoever none of them kept away is back. */
    static void tick() {
        WAS_UNSEEN.entrySet().removeIf(e -> {
            Entity who = e.getKey();
            if (KEPT.contains(who)) {
                return false;
            }
            who.setInvisible(e.getValue());
            if (who.level() instanceof ServerLevel level) {
                puff(level, who);
            }
            return true;
        });
        KEPT.clear();
    }

    static void clear() {
        WAS_UNSEEN.forEach(Entity::setInvisible);
        WAS_UNSEEN.clear();
        KEPT.clear();
    }

    private static void puff(ServerLevel level, Entity who) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, who.getX(), who.getY(0.5), who.getZ(), 40, 0.3, 0.6, 0.3, 0.05);
    }
}
