package dev.arcana.bestiary.api;

import dev.arcana.bestiary.engine.Burrow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** What another mod may change about worms: whom and what they flee, whom they come for, and whether they dig. */
public final class WormHooks {

    private static ToIntFunction<ServerPlayer> appeal = player -> 0;
    private static Predicate<ServerLevel> dig = level -> true;
    private static final List<BiFunction<ServerLevel, Vec3, Vec3>> HAVENS = new ArrayList<>();

    private WormHooks() {
    }

    /** For one mod, while the game starts: 0 as usual, more = felt from farther away, less than 0 = worms flee this player. */
    public static void setAppeal(ToIntFunction<ServerPlayer> of) {
        appeal = of;
    }

    /** For one mod, while the game starts: whether worms that eat tunnels do so here. */
    public static void setDig(Predicate<ServerLevel> here) {
        dig = here;
    }

    /** While the game starts: gives the middle of what keeps worms away from a place, or null. They ask every tick. */
    public static void addHaven(BiFunction<ServerLevel, Vec3, Vec3> near) {
        HAVENS.add(near);
    }

    public static int appeal(LivingEntity who) {
        return who instanceof ServerPlayer player ? appeal.applyAsInt(player) : 0;
    }

    public static boolean dig(ServerLevel level) {
        return dig.test(level);
    }

    /** What a worm at this place flees from, or null. */
    public static Vec3 fear(ServerLevel level, Vec3 at) {
        for (BiFunction<ServerLevel, Vec3, Vec3> haven : HAVENS) {
            Vec3 middle = haven.apply(level, at);
            if (middle != null) {
                return middle;
            }
        }
        for (ServerPlayer player : level.players()) {
            Vec3 middle = player.getBoundingBox().getCenter();
            if (middle.distanceToSqr(at) < Burrow.FEELS * Burrow.FEELS && player.isAlive() && !player.isSpectator()
                    && appeal(player) < 0) {
                return middle;
            }
        }
        return null;
    }
}
