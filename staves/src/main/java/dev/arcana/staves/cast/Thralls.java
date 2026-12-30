package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The hook through which another mod (the bestiary) lets spells bring enemies to the players' side. */
public final class Thralls {

    public interface Source {
        /** For this many ticks it fights for the players. */
        void charm(LivingEntity who, int ticks);

        /** If it dies within this many ticks, or just has, it rises again on the players' side. */
        void haunt(LivingEntity who, int ticks);

        /** Something small comes out of an egg, on the players' side. */
        void hatch(ServerLevel level, Vec3 at);
    }

    private static Source source;

    private Thralls() {
    }

    /** Sets the one source. Call it from a mod initializer. */
    public static void set(Source s) {
        source = s;
    }

    static void charm(LivingEntity who, int ticks) {
        if (source != null) {
            source.charm(who, ticks);
        }
    }

    static void hatch(ServerLevel level, Vec3 at) {
        if (source != null) {
            source.hatch(level, at);
        }
    }

    static void haunt(LivingEntity who, int ticks) {
        if (source != null) {
            source.haunt(who, ticks);
        }
    }
}
