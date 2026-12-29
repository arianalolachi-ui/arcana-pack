package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.ShotRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The hook through which another mod (perks) changes a player's shots. Used by the server when a staff fires and by
 * the client's aim preview, so the source has to know the player's perks on both sides.
 */
public final class CasterRules {

    @FunctionalInterface
    public interface Source {
        /**
         * @param preview true for the aim preview, which asks every tick: anything left to chance should then be left
         *                out
         */
        ShotRules of(Player caster, boolean preview);
    }

    @FunctionalInterface
    public interface FiredListener {
        /** A player's staff has just fired these spells from its crystal, in the direction {@code aim}. */
        void fired(ServerPlayer caster, List<Emission> shot, Vec3 aim);
    }

    private static FiredListener listener = (caster, shot, aim) -> {
    };
    private static Source source = (caster, preview) -> ShotRules.NONE;

    private CasterRules() {
    }

    /** Sets the one source of rules. Call it from a mod initializer. */
    public static void set(Source s) {
        source = s;
    }

    /** Sets the one listener for shots. Call it from a mod initializer. */
    public static void onFired(FiredListener l) {
        listener = l;
    }

    static void fired(ServerPlayer caster, List<Emission> shot, Vec3 aim) {
        listener.fired(caster, shot, aim);
    }

    public static ShotRules of(Player caster, boolean preview) {
        return source.of(caster, preview);
    }
}
