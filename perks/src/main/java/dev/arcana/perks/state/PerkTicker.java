package dev.arcana.perks.state;

import dev.arcana.perks.spirit.CopycatSpirit;
import dev.arcana.perks.spirit.FamishedSpirit;
import dev.arcana.perks.spirit.SmallSpirit;
import dev.arcana.perks.spirit.Weaver;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            StingingWake.clear();
            FarGrasp.clear();
            PerkBlasts.clear();
            Wards.clear();
            FoePerks.clear();
            MatterPerks.clear();
            Allies.clear();
            Spores.clear();
            SkyBeam.clear();
        });
    }

    private static void tick(MinecraftServer server) {
        WhenHurt.tick(server);
        int now = server.getTickCount();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SearingRay.tick(player, now);
            StingingWake.leave(player, now);
            GoldPerks.lure(player, now);
            FoePerks.sting(player, now);
            Wards.tick(player, now);
            MatterPerks.tick(player, now);
            Allies.garden(player, now);
            BellyPerks.tick(player, now);
            Spores.tick(player, now);
            Legs.tick(player, now);
            if (now % REFRESH_TICKS == 0) {
                // Something else may have changed the base health or cleared an effect.
                PerkManager.refresh(player);
                CopycatSpirit.keepCompany(player);
                FamishedSpirit.keepCompany(player);
                SmallSpirit.keepCompany(player);
                Weaver.keepCompany(player);
            }
        }
        StingingWake.tick(now);
        FarGrasp.tick(now);
        PerkBlasts.tick();
        FoePerks.tickGhosts(now);
        Spores.tickPods(now);
        SkyBeam.tick();
    }
}
