package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The hook through which another mod (the bestiary) lets spells use a player's gold. Without one nobody has any. */
public final class Purse {

    public interface Source {
        /** Asked on both sides: the aim preview needs it too. */
        int get(Player player);

        void spend(ServerPlayer player, int gold);

        /** Lets gold fall to the ground. */
        default void drop(ServerLevel level, Vec3 at, int gold) {
        }
    }

    private static Source source;

    private Purse() {
    }

    /** Sets the one source of gold. Call it from a mod initializer. */
    public static void set(Source s) {
        source = s;
    }

    static int of(Player player) {
        return source == null ? 0 : source.get(player);
    }

    static void spend(ServerPlayer player, int gold) {
        if (source != null && gold > 0) {
            source.spend(player, gold);
        }
    }

    static void drop(ServerLevel level, Vec3 at, int gold) {
        if (source != null) {
            source.drop(level, at, gold);
        }
    }
}
