package dev.arcana.world.run;

import dev.arcana.bestiary.api.Guardians;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.rules.BigMessage;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.registry.WorldBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What comes of breaking a rest room, as in Noita (docs/DESIGN.md section 9). Some of its bricks are watched, wherever the
 * blow comes from, until its way out has fallen shut. The first damage of a run brings a guardian; from then on one waits
 * in every rest room. The lines are Noita's own, typed in by hand (CLAUDE.md, rule 1).
 */
public final class Gods {

    /** The perk with which they let everything pass, once there is one. */
    public static final String PEACE = "peace_with_gods";
    /** With this many guardians killed the stronger one comes. */
    static final int ENOUGH = 3;

    static final String ANGERED = "You have angered the Gods";
    static final String VERY_ANGRY = "The Gods are very angry with you";
    static final String ENRAGED = "The Gods are enraged";
    static final String AT_PEACE = "The Gods look the other way";

    /** Every watched brick is looked at once in so many ticks. */
    private static final int ROUND = 10;
    private static final int SHAKE_EVERY = 5;
    private static final int LONG_SHAKE = 45;
    private static final int SHORT_SHAKE = 15;
    /** By layer. They are the same in every run. */
    private static final Map<Integer, List<int[]>> WATCHED = new HashMap<>();

    private static Predicate<ServerPlayer> peace = player -> PerkManager.taken(player).contains(PEACE);
    private static int shakeUntil;
    private static String lastSaid = "";

    private Gods() {
    }

    static void init() {
        Guardians.DEFEATED.register((level, guardian, enraged, at) -> {
            MinecraftServer server = level.getServer();
            if (!enraged && level == Runs.level(server) && Runs.active(server) && Runs.state(server).guardianFell() >= ENOUGH) {
                say(server, ENRAGED, at, SHORT_SHAKE);
            }
        });
    }

    /** What they said last, or nothing if this has been asked since. For the tests. */
    public static String said() {
        String said = lastSaid;
        lastSaid = "";
        return said;
    }

    /** How to know who has the perk with which they let everything pass. */
    public static void peace(Predicate<ServerPlayer> has) {
        peace = has;
    }

    static void tick(MinecraftServer server, List<ServerPlayer> players) {
        int now = server.getTickCount();
        if (now < shakeUntil && now % SHAKE_EVERY == 0) {
            // The game's own jolt of being hit, without the harm.
            players.forEach(p -> p.connection.send(new ClientboundHurtAnimationPacket(p.getId(), now % 360 * 47.0F)));
        }
        if (Runs.state(server).isAngry() && atPeace(players)) {
            Runs.state(server).calm();
            Guardians.pacify(Runs.level(server));
        }
        for (int world : Runs.worlds(players, 0)) {
            for (RestRoom room : Runs.openNear(server, world, players)) {
                if (!Runs.state(server).isDamaged(world, room.layer())) {
                    BlockPos gone = look(server, world, room, now % ROUND);
                    if (gone != null) {
                        damaged(server, world, room, Vec3.atCenterOf(gone), players);
                    }
                }
            }
        }
    }

    private static boolean atPeace(List<ServerPlayer> players) {
        return players.stream().anyMatch(peace);
    }

    /** A watched brick that is no longer one, or null. */
    private static BlockPos look(MinecraftServer server, int world, RestRoom room, int part) {
        List<int[]> watched = WATCHED.computeIfAbsent(room.layer(), i -> room.watched());
        ServerLevel level = Runs.level(server);
        Block brick = WorldBlocks.state(Mat.BRICK).getBlock();
        BlockPos origin = Runs.block(server, world, 0, 0, 0);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = part; i < watched.size(); i += ROUND) {
            int[] w = watched.get(i);
            pos.setWithOffset(origin, w[0], w[1], w[2]);
            if (level.isLoaded(pos) && !level.getBlockState(pos).is(brick)) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static void damaged(MinecraftServer server, int world, RestRoom room, Vec3 at, List<ServerPlayer> players) {
        RunState state = Runs.state(server);
        Runs.prepare(server, world, room); // so that nothing more than one guardian comes when somebody enters
        state.damage(world, room.layer());
        if (atPeace(players)) {
            say(server, AT_PEACE, at, 0);
            return;
        }
        if (!state.isAngry()) {
            state.anger();
            send(server, world, room);
        }
        say(server, state.guardians() < ENOUGH ? ANGERED : VERY_ANGRY, at, LONG_SHAKE);
    }

    /** Somebody comes into a rest room for the first time. */
    static void prepared(MinecraftServer server, int world, RestRoom room) {
        if (Runs.state(server).isAngry() && !atPeace(Runs.players(server))) {
            send(server, world, room);
        }
    }

    private static void send(MinecraftServer server, int world, RestRoom room) {
        Vec3 above = Runs.at(server, world, RestRoom.ALTAR_X, room.altarY() + 4, RestRoom.MID_Z);
        Guardians.send(Runs.level(server), above, Runs.state(server).guardians() >= ENOUGH);
    }

    private static void say(MinecraftServer server, String line, Vec3 at, int shake) {
        lastSaid = line;
        shakeUntil = server.getTickCount() + shake;
        BigMessage.show(Runs.players(server), line);
        Runs.level(server).playSound(null, BlockPos.containing(at), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 6.0F, 0.5F);
    }
}
