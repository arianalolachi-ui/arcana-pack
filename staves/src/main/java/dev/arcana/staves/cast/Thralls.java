package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The hook through which another mod (the bestiary) lets spells bring enemies to the players' side. */
public final class Thralls {

    /** Who a spell can call. */
    public enum Who {
        /** Something small out of an egg, on the players' side. */
        HATCHLING,
        /** A small flying rock, on the players' side. */
        COBBLING,
        /** A ghost with a staff of its own, on the players' side. */
        WRAITH,
        /** The largest of the worms. It is on nobody's side. */
        GREAT_WORM
    }

    public interface Source {
        /** For this many ticks it fights for the players. */
        void charm(LivingEntity who, int ticks);

        /** If it dies within this many ticks, or just has, it rises again on the players' side. */
        void haunt(LivingEntity who, int ticks);

        /** Brings one of them into the world, unless there are plenty already. */
        void call(ServerLevel level, Vec3 at, Who who);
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

    static void call(ServerLevel level, Vec3 at, Who who) {
        if (source != null) {
            source.call(level, at, who);
        }
    }

    static void haunt(LivingEntity who, int ticks) {
        if (source != null) {
            source.haunt(who, ticks);
        }
    }
}
