package dev.arcana.bestiary.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The players' bolts in the air. Without the staves mod there are none; compat/StavesHooks fills this in. */
public interface Incoming {

    /**
     * @param damage what it does to whoever it hits, without its blast
     * @param stop   takes it out of the air
     */
    record Bolt(LivingEntity from, Vec3 pos, Vec3 velocity, double damage, Runnable stop) {
    }

    List<Bolt> near(ServerLevel level, Vec3 at, double radius);

    static Incoming get() {
        return Holder.incoming;
    }

    static void set(Incoming incoming) {
        Holder.incoming = incoming;
    }

    final class Holder {
        private static Incoming incoming = (level, at, radius) -> List.of();

        private Holder() {
        }
    }
}
