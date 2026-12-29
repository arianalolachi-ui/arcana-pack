package dev.arcana.perks.state;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Who has which perks. The run ({@link RunData}) is what counts and what is saved; every player carries a copy of
 * their own list, which their client gets too (icons, aim preview, sightline).
 */
public final class PerkManager {

    private static final AttachmentType<List<String>> TAKEN = AttachmentRegistry.create(ArcanaPerks.id("taken"),
            b -> b.syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.targetOnly()));

    /** World-wide perks somebody in the run has, whoever it is. */
    private static final AttachmentType<List<String>> SHARED = AttachmentRegistry.create(ArcanaPerks.id("shared"),
            b -> b.syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.targetOnly()));

    /** What the next reroll costs. */
    private static final AttachmentType<Long> REROLL_PRICE = AttachmentRegistry.create(ArcanaPerks.id("reroll_price"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

    private PerkManager() {
    }

    public static void init() {
        ServerPlayerEvents.JOIN.register(player -> {
            MinecraftServer server = player.level().getServer();
            if (run(server).join(player.getUUID())) {
                RunData.of(server).setDirty();
            }
            refresh(player);
        });
        // Perks survive death for now: what death means in a run is still an open question (docs/DESIGN.md).
        ServerPlayerEvents.AFTER_RESPAWN.register((before, after, alive) -> {
            refresh(after);
            if (!alive) {
                after.setHealth(after.getMaxHealth()); // the game filled it up before the perks raised the maximum
            }
        });
    }

    /** The player's perk ids in the order they were taken, one entry per copy. Works on both sides. */
    public static List<String> taken(Player player) {
        return player.getAttachedOrElse(TAKEN, List.of());
    }

    public static boolean has(Player player, Perk perk) {
        return taken(player).contains(perk.id());
    }

    /** Whether anyone in this player's run has a world-wide perk. Works on both sides. */
    public static boolean inRun(Player player, Perk perk) {
        return player.getAttachedOrElse(SHARED, List.of()).contains(perk.id());
    }

    /** What the next reroll costs, in gold. Works on both sides. */
    public static long rerollPrice(Player player) {
        return player.getAttachedOrElse(REROLL_PRICE, PerkRun.REROLL_BASE_PRICE);
    }

    public static PerkRun run(MinecraftServer server) {
        return RunData.of(server).run();
    }

    /** Gives a player a perk. Returns all they got from it, or nothing if they can't take it. */
    public static List<Perk> take(ServerPlayer player, Perk perk) {
        MinecraftServer server = player.level().getServer();
        List<Perk> got = run(server).take(player.getUUID(), perk);
        changed(server);
        got.forEach(p -> PerkEffects.onTaken(player, p));
        return got;
    }

    /** Raises a player's maximum health for good, by a share of what everyone starts with. */
    static void gainHealth(ServerPlayer player, double share) {
        MinecraftServer server = player.level().getServer();
        run(server).gainHealth(player.getUUID(), share);
        changed(server);
    }

    /** Uses up one of the player's Second Winds. False if there is none left. */
    static boolean useSecondWind(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        boolean used = run(server).useSecondWind(player.getUUID());
        if (used) {
            changed(server);
        }
        return used;
    }

    public static int remove(ServerPlayer player, Perk perk) {
        MinecraftServer server = player.level().getServer();
        int copies = run(server).remove(player.getUUID(), perk);
        changed(server);
        return copies;
    }

    public static void clear(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        run(server).clear(player.getUUID());
        changed(server);
    }

    /**
     * Starts over with another offer list: nobody has any perks, and rerolls are cheap again. Players who are away
     * become part of it when they come back.
     */
    public static void newRun(MinecraftServer server, long seed) {
        RunData.of(server).start(seed);
        server.getPlayerList().getPlayers().forEach(p -> run(server).join(p.getUUID()));
        changed(server);
    }

    /** Call after anything changed in the run: saves it and brings the players' copies up to date. */
    public static void changed(MinecraftServer server) {
        RunData.of(server).setDirty();
        server.getPlayerList().getPlayers().forEach(PerkManager::refresh);
    }

    /** Brings what a player carries in line with the run. Changes nothing if it already is. */
    static void refresh(ServerPlayer player) {
        PerkRun run = run(player.level().getServer());
        List<String> now = run.perksOf(player.getUUID());
        if (!now.equals(taken(player))) {
            player.setAttached(TAKEN, now);
        }
        List<String> shared = run.shared();
        if (!shared.equals(player.getAttachedOrElse(SHARED, List.of()))) {
            player.setAttached(SHARED, shared);
        }
        if (run.rerollPrice() != rerollPrice(player)) {
            player.setAttached(REROLL_PRICE, run.rerollPrice());
        }
        if (inRun(player, Perks.ORDERLY_STAVES)) {
            StaffUpgrades.keepOrder(player);
        }
        PerkEffects.applyAttributes(player, now, run.healthGained(player.getUUID()));
    }
}
