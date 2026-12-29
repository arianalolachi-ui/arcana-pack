package dev.arcana.perks.state;

import dev.arcana.perks.spirit.CopycatSpirit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The perks' one stop per server tick. */
public final class PerkTicker {

    private static final int REFRESH_TICKS = 20;

    private PerkTicker() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(PerkTicker::tick);
    }

    private static void tick(MinecraftServer server) {
        WhenHurt.tick(server);
        int now = server.getTickCount();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SearingRay.tick(player, now);
            if (now % REFRESH_TICKS == 0) {
                // Something else may have changed the base health or cleared an effect.
                PerkManager.refresh(player);
                CopycatSpirit.keepCompany(player);
            }
        }
    }
}
