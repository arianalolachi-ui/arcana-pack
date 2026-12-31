package dev.arcana.world.run;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.staves.cast.Absence;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.network.RunOverPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Death in a run (docs/DESIGN.md section 7). Whoever dies stays dead, keeps what they carry, and watches someone who is
 * still alive, until a living player uses the Waking Stone of a rest room. With nobody alive the run is over, as it is in
 * Noita, and every screen offers a new one. A won run ends the same way ({@link Ending}), for the dead too.
 *
 * <p>To Minecraft the dead are spectators locked to the camera of a living player. Dying is caught before Minecraft's own
 * death, so there is no death screen, no respawn and nothing on the ground. Outside the descent death is Minecraft's.
 */
public final class Fallen {

    /** What someone woken has, as a share of their maximum. */
    public static final float WOKEN_HEALTH = 0.5F;
    /** How long nobody has to be alive before the run ends: long enough to see what happened. */
    private static final int END_TICKS = 25;
    /** A world opened with only dead players in it waits this long for someone alive to join. */
    private static final int WAIT_TICKS = 2 * 60 * 20;
    private static final int REMIND_TICKS = 40;
    /** Perks that cheat death (Second Wind, Last Thread) are asked first. */
    private static final Identifier LAST = ArcanaWorld.id("after_perks");

    /** Whether someone alive has been here since the world was opened, and for how long nobody has been. */
    private static boolean seenAlive;
    private static int nobodyFor;

    private Fallen() {
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
        ServerLivingEntityEvents.ALLOW_DEATH.register(LAST, (entity, source, amount) ->
                !(entity instanceof ServerPlayer player) || !inRun(player) || fall(player, source.getLocalizedDeathMessage(player)));
        // Someone who can never come back from Nowhere has lost the run; in Noita only a new one helps.
        Absence.onLost(player -> {
            if (inRun(player)) {
                fall(player, Component.literal(player.getName().getString() + " ceased to exist"));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ArcanaEnemy && entity.level().dimension().equals(ArcanaWorld.DESCENT)
                    && (source.getEntity() instanceof Player || entity.getKillCredit() instanceof Player)) {
                RunState state = Runs.state(entity.level().getServer());
                state.count(state.tally().kill());
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            seenAlive = false;
            nobodyFor = 0;
        });
    }

    static boolean inDescent(ServerPlayer player) {
        return player.level().dimension().equals(ArcanaWorld.DESCENT);
    }

    static boolean inRun(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return Runs.active(server) && inDescent(player)
                && Descent.slotAt(player.blockPosition().getZ()) == Runs.state(server).slot();
    }

    /** Always returns false: Minecraft is not to do any dying of its own. */
    private static boolean fall(ServerPlayer player, Component message) {
        MinecraftServer server = player.level().getServer();
        player.setHealth(1);
        if (Runs.state(server).fall(player.getUUID())) {
            ServerLevel level = player.level();
            level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(0.5), player.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
            server.getPlayerList().broadcastSystemMessage(message, false);
            Ending.takeFrom(player);
            lieDown(player);
        }
        return false;
    }

    private static void lieDown(ServerPlayer player) {
        player.closeContainer();
        player.stopUsingItem();
        player.removeAllEffects();
        player.clearFire();
        player.setDeltaMovement(Vec3.ZERO);
        player.setGameMode(GameType.SPECTATOR);
    }

    /** Back to playing, whatever it was before. Does nothing for someone who isn't a spectator. */
    static void standUp(ServerPlayer player) {
        if (player.isSpectator()) {
            GameType before = player.gameMode.getPreviousGameModeForPlayer();
            player.setCamera(player);
            player.setGameMode(before == null || before == GameType.SPECTATOR ? GameType.SURVIVAL : before);
        }
    }

    /** Everyone online who is dead in this run. */
    public static List<ServerPlayer> online(MinecraftServer server) {
        RunState state = Runs.state(server);
        return server.getPlayerList().getPlayers().stream().filter(p -> state.isFallen(p.getUUID())).toList();
    }

    /** Someone alive uses a Waking Stone: every dead player who is online stands beside it. Returns how many that were. */
    public static int wakeAll(ServerPlayer by, BlockPos stone) {
        MinecraftServer server = by.level().getServer();
        RunState state = Runs.state(server);
        if (state.isOver() || state.isFallen(by.getUUID())) {
            return 0;
        }
        List<ServerPlayer> dead = online(server);
        for (ServerPlayer player : dead) {
            state.wake(player.getUUID());
            standUp(player);
            Vec3 beside = Vec3.atBottomCenterOf(stone).add(-1.5, 0, -1.5);
            player.teleportTo(by.level(), beside.x, beside.y, beside.z, Set.of(), -45.0F, 0.0F, true);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.setHealth(player.getMaxHealth() * WOKEN_HEALTH);
            player.sendOverlayMessage(Component.literal(by.getName().getString() + " woke you."));
            by.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, beside.x, beside.y + 1, beside.z, 50, 0.4, 0.8, 0.4, 0.04);
        }
        if (dead.isEmpty()) {
            by.sendOverlayMessage(Component.literal("Nobody here needs waking."));
        } else {
            by.level().playSound(null, stone, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 1.2F, 0.8F);
        }
        return dead.size();
    }

    /** Anyone in the run may start the next one once it is over. A second press finds it running and does nothing. */
    public static void askForNewRun(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (Runs.active(server) && Runs.state(server).isOver()) {
            Runs.start(server);
        }
    }

    /** Every tick of a run, with those alive in it. */
    static void tick(MinecraftServer server, List<ServerPlayer> alive) {
        RunState state = Runs.state(server);
        if (state.isOver()) {
            if (server.getTickCount() % REMIND_TICKS == 0) {
                // Whoever left alive and comes back now is too late.
                alive.stream().filter(p -> state.fall(p.getUUID())).forEach(Fallen::lieDown);
                online(server).forEach(p -> RunOverPayload.send(p, true, state.isWon(), state.tally()));
            }
            return;
        }
        boolean remind = server.getTickCount() % REMIND_TICKS == 0;
        List<ServerPlayer> dead = online(server);
        if (!alive.isEmpty()) {
            seenAlive = true;
            nobodyFor = 0;
            state.count(state.tally().tick());
            for (ServerPlayer player : dead) {
                watch(player, alive, remind);
            }
        } else if (!dead.isEmpty()) {
            nobodyFor++;
            if (nobodyFor > (seenAlive ? END_TICKS : WAIT_TICKS)) {
                end(server, dead);
            } else if (remind && !seenAlive) {
                dead.forEach(p -> p.sendOverlayMessage(Component.literal("Waiting for someone alive: "
                        + (WAIT_TICKS - nobodyFor) / 20 + " seconds, then the run is over.")));
            }
        }
    }

    /** Keeps a dead player's camera on someone alive, also when they try to leave it. */
    private static void watch(ServerPlayer dead, List<ServerPlayer> alive, boolean remind) {
        if (!dead.isSpectator()) {
            lieDown(dead);
        }
        if (!(dead.getCamera() instanceof ServerPlayer watched) || !alive.contains(watched)) {
            dead.setCamera(alive.getFirst());
        }
        if (remind) {
            String name = dead.getCamera().getName().getString();
            dead.sendOverlayMessage(Component.literal("You are dead. " + (Ending.restRoomsLeft(dead.level().getServer())
                    ? name + " can wake you at the Waking Stone in a rest room." : name + " can still win for you both.")));
        }
    }

    private static void end(MinecraftServer server, List<ServerPlayer> dead) {
        RunState state = Runs.state(server);
        state.end(state.tally().withGold(dead.stream().mapToInt(Gold::get).max().orElse(0)));
        for (ServerPlayer player : dead) {
            RunOverPayload.send(player, true, false, state.tally());
        }
    }

    /** The run is won, for the living and the dead. */
    static void win(MinecraftServer server) {
        RunState state = Runs.state(server);
        for (ServerPlayer player : Runs.players(server)) {
            state.fall(player.getUUID());
            lieDown(player);
        }
        List<ServerPlayer> all = online(server);
        state.end(state.tally().withGold(all.stream().mapToInt(Gold::get).max().orElse(0)));
        all.forEach(p -> RunOverPayload.send(p, true, true, state.tally()));
    }
}
