package dev.arcana.perks.state;

import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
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
 * Which perks the run has. They belong to everyone in it, whoever took them. The run ({@link RunData}) is what counts and
 * what is saved; every player carries a copy of the list, which their client gets too (icons, aim preview, sightline).
 */
public final class PerkManager {

    private static final AttachmentType<List<String>> TAKEN = AttachmentRegistry.create(ArcanaPerks.id("taken"),
            b -> b.syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.targetOnly()));

    /** Who took each entry of {@link #TAKEN}. */
    private static final AttachmentType<List<String>> TAKEN_BY = AttachmentRegistry.create(ArcanaPerks.id("taken_by"),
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

    /** The names of those who took each of the {@link #taken} perks, empty where nobody knows. Works on both sides. */
    public static List<String> takenBy(Player player) {
        return player.getAttachedOrElse(TAKEN_BY, List.of());
    }

    /** What the next reroll costs, in gold. Works on both sides. */
    public static long rerollPrice(Player player) {
        return player.getAttachedOrElse(REROLL_PRICE, PerkRun.REROLL_BASE_PRICE);
    }

    public static PerkRun run(MinecraftServer server) {
        return RunData.of(server).run();
    }

    /** A player takes a perk, for everyone in the run. Returns all that came of it, or nothing if it can't be taken. */
    public static List<Perk> take(ServerPlayer player, Perk perk) {
        MinecraftServer server = player.level().getServer();
        List<Perk> got = run(server).take(player.getName().getString(), perk);
        if (got.isEmpty()) {
            return got;
        }
        RunData.of(server).setDirty();
        // What it does to them comes before what it lays at their feet; then the others.
        sync(player);
        settle(player, got);
        got.forEach(p -> PerkEffects.gift(player, p));
        changed(server);
        if (server.getPlayerList().getPlayerCount() > 1) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(player.getName().getString() + " took "
                    + got.stream().map(Perk::name).collect(Collectors.joining(", ")) + "."), false);
        }
        return got;
    }

    /** Raises a player's maximum health for good, by a share of what everyone starts with. */
    static void gainHealth(ServerPlayer player, double share) {
        run(player.level().getServer()).gainHealth(player.getUUID(), share);
        sync(player);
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

    /** Takes all copies of a perk away from everyone. Returns how many there were. */
    public static int remove(MinecraftServer server, Perk perk) {
        int copies = run(server).remove(perk);
        changed(server);
        return copies;
    }

    /** Takes all perks away from everyone. */
    public static void clear(MinecraftServer server) {
        run(server).clear();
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
        sync(player);
        settle(player, List.of());
    }

    private static void sync(ServerPlayer player) {
        PerkRun run = run(player.level().getServer());
        List<String> now = run.perksOf(player.getUUID());
        List<String> by = run.picks().stream().map(PerkRun.Pick::by).toList();
        if (!by.equals(takenBy(player))) {
            player.setAttached(TAKEN_BY, by); // first, so that a client that sees a new perk knows who took it
        }
        if (!now.equals(taken(player))) {
            player.setAttached(TAKEN, now);
        }
        if (run.rerollPrice() != rerollPrice(player)) {
            player.setAttached(REROLL_PRICE, run.rerollPrice());
        }
        if (has(player, Perks.ORDERLY_STAVES)) {
            StaffUpgrades.keepOrder(player);
        }
        PerkEffects.applyAttributes(player, now, run.healthGained(player.getUUID()));
    }

    /**
     * Gives a player the one-off changes they are still owed. The dead get theirs when they are back, and a change to a staff
     * waits until there is one.
     *
     * @param picked perks they have just taken themselves: those don't wait, and are wasted without a staff (as in Noita)
     */
    private static void settle(ServerPlayer player, List<Perk> picked) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        PerkRun run = run(server);
        for (Perk perk : run.owed(player.getUUID())) {
            if (!picked.contains(perk) && StaffUpgrades.waits(player, perk)) {
                continue;
            }
            List<String> before = run.before(player.getUUID(), perk);
            run.settle(player.getUUID(), perk);
            RunData.of(server).setDirty();
            PerkEffects.change(player, perk, before);
        }
    }
}
