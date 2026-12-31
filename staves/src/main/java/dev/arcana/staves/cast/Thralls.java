package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
        GREAT_WORM,
        /** A duck or one of three kinds of sheep, in nobody's service. */
        ANIMAL
    }

    /** What a spell can turn someone into. */
    public enum Shape {
        /** A sheep, now and then one with wings. */
        SHEEP,
        /** Nearly anything alive. */
        ANYTHING
    }

    public interface Source {
        /** For this many ticks it fights for the players. */
        void charm(LivingEntity who, int ticks);

        /** If it dies within this many ticks, or just has, it rises again on the players' side. */
        void haunt(LivingEntity who, int ticks);

        /** Brings one of them into the world, unless there are plenty already. */
        void call(ServerLevel level, Vec3 at, Who who);

        /** Turns someone into something else for this many ticks. Bosses and whoever is changed already stay as they are. */
        void change(LivingEntity who, Shape into, int ticks);

        /** Whether this player is something else right now, with no hands for a staff. Asked on the client too. */
        boolean isChanged(Player who);
    }

    private static Source source;

    private Thralls() {
    }

    /** Sets the one source. Call it from a mod initializer. */
    public static void set(Source s) {
        source = s;
    }

    /** Whether this player is something else right now, and can neither cast, kick nor take anything. */
    public static boolean isChanged(Player who) {
        return source != null && source.isChanged(who);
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

    static void change(LivingEntity who, Shape into, int ticks) {
        if (source != null) {
            source.change(who, into, ticks);
        }
    }

    static void haunt(LivingEntity who, int ticks) {
        if (source != null) {
            source.haunt(who, ticks);
        }
    }
}
