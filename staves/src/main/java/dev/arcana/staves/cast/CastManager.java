package dev.arcana.staves.cast;

import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Shot;
import dev.arcana.staves.engine.ShotResult;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Server-side driver: turns trigger pulls into bolts and advances every live bolt once per server tick.
 *
 * <p>A pull of the trigger is one {@link Shot}: it fires the next spell(s) in the staff's row and the
 * staff remembers where it is (see {@link StaffData}). Holding the use button simply pulls again
 * whenever the staff is ready, so there is no per-player session state on the server.
 *
 * <p>Performance notes: no entities, a hard cap on live bolts, particle output proportional to bolt
 * travel distance, and one small component write per shot (mana regenerates lazily from a timestamp).
 */
public final class CastManager {
    /** Hard cap on live bolts across the whole server. Extra bolts are simply not created. */
    public static final int MAX_BOLTS = 300;
    /** Bolts never hurt players unless this is switched on (co-op default). */
    public static final boolean FRIENDLY_FIRE = false;

    private static final List<Bolt> BOLTS = new ArrayList<>();

    private CastManager() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CastManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BOLTS.clear());
    }

    static boolean hasRoom(int pending) {
        return BOLTS.size() + pending < MAX_BOLTS;
    }

    /**
     * Pulls the trigger once on {@code stack}. Does nothing if the staff is still waiting out its cast
     * delay or recharge, or has no spells. Returns true if a shot was taken (even one where every spell
     * was skipped for lack of mana, which still moves the staff along its row).
     */
    public static boolean tryFire(ServerPlayer player, ItemStack stack, StaffTier tier) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
        if (!data.isReady(now)) {
            return false;
        }
        List<SpellDef> deck = Spells.deck(data.spells());
        if (deck.isEmpty()) {
            return false;
        }
        StaffStats stats = tier.stats();
        ShotResult result = Shot.fire(stats, deck, data.wandState(), data.manaNow(stats, now));
        stack.set(ModComponents.STAFF_DATA, data.afterShot(result, now));

        Vec3 look = player.getLookAngle();
        Vec3 origin = player.getEyePosition().add(look.scale(1.0)).add(0.0, -0.25, 0.0);
        List<Bolt> fresh = new ArrayList<>();
        for (Emission e : result.emissions()) {
            Bolt.spawn(level, player, origin, look, e, stats.spreadDeg(), fresh);
        }
        BOLTS.addAll(fresh);

        player.sendOverlayMessage(Component.literal(status(stats, deck, result)));
        return true;
    }

    /** "Mana 45/100 | next: Fire Bolt", with "(out of mana)" or "(recharging)" where it applies. */
    private static String status(StaffStats stats, List<SpellDef> deck, ShotResult result) {
        StringBuilder sb = new StringBuilder("Mana ")
                .append(Math.round(result.manaLeft())).append('/').append(Math.round(stats.manaMax()));
        if (result.reloaded()) {
            sb.append(" | recharging");
        } else {
            sb.append(" | next: ").append(deck.get(result.next().pos()).displayName());
        }
        if (result.fizzles() > 0) {
            sb.append(" (out of mana)");
        }
        return sb.toString();
    }

    private static void tick(MinecraftServer server) {
        List<Bolt> spawned = new ArrayList<>();
        Iterator<Bolt> bolts = BOLTS.iterator();
        while (bolts.hasNext()) {
            if (bolts.next().tick(spawned)) {
                bolts.remove();
            }
        }
        BOLTS.addAll(spawned);

        ambient(server);
    }

    /** Sparkles around a held high-tier staff. Every 6 ticks, a handful of particles per player. */
    private static void ambient(MinecraftServer server) {
        if (server.getTickCount() % 6 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.getMainHandItem().getItem() instanceof StaffItem staff)) {
                continue;
            }
            ParticleOptions particle = McUtil.ambient(staff.tier());
            if (particle == null) {
                continue;
            }
            Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0.0, -0.45, 0.0);
            player.level().sendParticles(particle,
                    McUtil.x(at), McUtil.y(at), McUtil.z(at), 2, 0.25, 0.25, 0.25, 0.01);
        }
    }
}
