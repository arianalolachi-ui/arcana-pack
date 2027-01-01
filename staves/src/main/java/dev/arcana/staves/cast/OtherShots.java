package dev.arcana.staves.cast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** The hook through which another mod (bestiary) shows its shots to the spells that stop or bend whatever flies. */
public final class OtherShots {

    /** Something in the air: a bolt of ours or a shot of another mod's. */
    public interface Shot {
        Vec3 pos();

        /** In blocks per tick. */
        Vec3 velocity();

        /** What it does to whoever it hits, in points of health. */
        double damage();

        boolean by(UUID shooter);

        /** Who shot it, or null if they are gone. */
        Entity shooter();

        /** Whether it comes from this one or from their side. */
        boolean isFriendOf(Entity who);

        void send(Vec3 velocity);

        /** Takes it out of the air; it doesn't go off. */
        void stop();
    }

    @FunctionalInterface
    public interface Source {
        List<? extends Shot> near(ServerLevel level, Vec3 at, double radius);
    }

    private static Source source = (level, at, radius) -> List.of();

    private OtherShots() {
    }

    /** Sets the one source of other shots. Call it from a mod initializer. */
    public static void set(Source s) {
        source = s;
    }

    static List<? extends Shot> near(ServerLevel level, Vec3 at, double radius) {
        return source.near(level, at, radius);
    }
}
