package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Enemies' shots in the air, which another mod (the bestiary) knows: the hook for shields on projectiles. */
public final class Incoming {

    @FunctionalInterface
    public interface Source {
        /** Every shot near a point that an enemy fired. */
        List<AirBolt> near(ServerLevel level, Vec3 at, double radius);
    }

    private static Source source = (level, at, radius) -> List.of();

    private Incoming() {
    }

    /** Sets the one source. Call it from a mod initializer. */
    public static void set(Source shots) {
        source = shots;
    }

    static List<AirBolt> near(ServerLevel level, Vec3 at, double radius) {
        return source.near(level, at, radius);
    }
}
