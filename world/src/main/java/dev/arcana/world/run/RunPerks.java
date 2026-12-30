package dev.arcana.world.run;

import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.world.engine.Area;
import dev.arcana.world.engine.HeartRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;

/**
 * Perks that need the run. The perks mod can't see this one, so they work from here, by id: they start to do something
 * once {@code perks/engine/Perks} has perks with these ids.
 */
public final class RunPerks {

    /** Healing the first time you enter each area, see {@link #enter}. */
    public static final String AREA_HEALING = "healthy_exploration";
    /** Hearts found in the caves give more, for everyone in the run. */
    public static final String STRONGER_HEARTS = "stronger_hearts";
    /** Of a player's 100 health. */
    public static final int AREA_HEAL = 60;

    private RunPerks() {
    }

    /** What a heart found in the caves adds to the maximum right now. */
    public static double foundHeart(MinecraftServer server) {
        PerkRun run = PerkManager.run(server);
        return HeartRules.found(run.members().stream()
                .mapToInt(id -> Collections.frequency(run.perksOf(id), STRONGER_HEARTS)).sum());
    }

    /** Called while a player is in an area. As in Noita an area only counts as used up once it has healed. */
    static void enter(ServerPlayer player, Area area) {
        if (PerkManager.run(player.level().getServer()).perksOf(player.getUUID()).contains(AREA_HEALING)) {
            healOnce(player, area);
        }
    }

    /** Heals the player if this is the first time for the area. */
    public static boolean healOnce(ServerPlayer player, Area area) {
        if (!Runs.state(player.level().getServer()).healIn(player.getUUID(), area.id())) {
            return false;
        }
        player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + AREA_HEAL));
        player.sendOverlayMessage(Component.literal("A new place. You feel better."));
        return true;
    }
}
