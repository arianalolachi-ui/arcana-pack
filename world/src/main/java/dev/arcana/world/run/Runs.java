package dev.arcana.world.run;

import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.api.Guardians;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.perks.state.Allies;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.GodMessages;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Area;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.engine.Tally;
import dev.arcana.world.gen.DescentGenerator;
import dev.arcana.world.network.RunOverPayload;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.rest.Hearts;
import dev.arcana.world.rest.RestRooms;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.UUID;

/**
 * The run everyone in this world plays: starting it, going down through portals, and closing rest rooms behind the
 * players. All positions of the engine are turned into world positions here ({@link #at}).
 */
public final class Runs {

    /** Looking along the descent, to the right of the layout. */
    private static final float FACING = -90.0F;
    private static final int CLOSE_CHECK_TICKS = 5;
    private static final int GUARD_TICKS = 2;
    private static final int FORGET_TICKS = 200;
    /** Rest rooms further from everyone than this are nobody's business. */
    private static final double GUARD_REACH = 64;
    /** Chunks get made this far from a player and more, so layouts this near stay at hand. */
    private static final double KEEP_REACH = 256;
    private static final double LANDING = 24;
    private static final double SIGHT = 24;

    /** As in Noita a new game puts you straight into the descent. Off with {@code -Darcana.autostart=false}, for testing. */
    private static final boolean AUTO_START = !"false".equals(System.getProperty("arcana.autostart"));

    /** The area each player was last seen in. Not worth saving. */
    private static final Map<UUID, String> AREAS = new HashMap<>();

    private Runs() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Runs::tick);
        ServerPlayerEvents.LEAVE.register(player -> {
            AREAS.remove(player.getUUID());
            MinecraftServer server = player.level().getServer();
            if (active(server) && players(server).stream().anyMatch(p -> p != player)) {
                Ending.takeFrom(player);
            }
        });
        ServerPlayerEvents.JOIN.register(player ->
                join(player, AUTO_START && player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0));
        Ending.init();
        Gods.init();
    }

    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(ArcanaWorld.DESCENT);
    }

    public static RunState state(MinecraftServer server) {
        return RunState.of(server);
    }

    public static boolean active(MinecraftServer server) {
        return state(server).slot() >= 0 && level(server) != null;
    }

    /** The current run's main world. */
    public static RunPlan plan(MinecraftServer server) {
        return plan(server, Descent.MAIN_WORLD);
    }

    public static RunPlan plan(MinecraftServer server, int world) {
        return generator(server).plan(state(server).slot(), world);
    }

    public static DescentGenerator generator(MinecraftServer server) {
        return (DescentGenerator) level(server).getChunkSource().getGenerator();
    }

    /** Which of the run's worlds someone is in. */
    public static int worldOf(ServerPlayer player) {
        return Descent.worldAt(player.getBlockX());
    }

    /** The worlds these players are in, or no further than this from. */
    static Set<Integer> worlds(List<ServerPlayer> players, double near) {
        Set<Integer> worlds = new TreeSet<>();
        for (ServerPlayer player : players) {
            for (int world = Descent.worldAt((int) Math.floor(player.getX() - near));
                    world <= Descent.worldAt((int) Math.floor(player.getX() + near)); world++) {
                worlds.add(world);
            }
        }
        return worlds;
    }

    /** Middle of a block of the current run's main world. */
    public static Vec3 at(MinecraftServer server, int x, int y, int z) {
        return at(server, Descent.MAIN_WORLD, x, y, z);
    }

    /** Middle of a block in one of the current run's worlds. */
    public static Vec3 at(MinecraftServer server, int world, int x, int y, int z) {
        return Vec3.atLowerCornerWithOffset(block(server, world, x, y, z), 0.5, 0, 0.5);
    }

    public static BlockPos block(MinecraftServer server, int x, int y, int z) {
        return block(server, Descent.MAIN_WORLD, x, y, z);
    }

    public static BlockPos block(MinecraftServer server, int world, int x, int y, int z) {
        return new BlockPos(Descent.originX(world) + x, y, Descent.originZ(state(server).slot()) + z);
    }

    /** Starts the next run with everyone who is online: other caves, other perks, and nothing carried over. */
    public static void start(MinecraftServer server) {
        BossFight.clear(level(server));
        state(server).next();
        Guardians.clear(level(server));
        PerkManager.newRun(server, plan(server).seed());
        GodMessages.newRun();
        List<ServerPlayer> players = List.copyOf(server.getPlayerList().getPlayers());
        // Here and not in begin: whoever joins later must not empty the purse that everybody shares.
        players.forEach(player -> Gold.spend(player, Gold.get(player)));
        players.forEach(Runs::begin);
    }

    /**
     * Somebody comes into the game.
     *
     * @param fresh they have never been in this Minecraft world: they start the first run, or join the one that is on
     */
    public static void join(ServerPlayer player, boolean fresh) {
        MinecraftServer server = player.level().getServer();
        if (level(server) == null) {
            return;
        }
        if (state(server).isOutdated()) {
            // Its land has the rest rooms of an older version: nobody could go on in it.
            start(server);
        } else if (!active(server)) {
            if (fresh) {
                start(server);
            }
        } else if (!Fallen.inRun(player)) {
            // Someone who comes back after the others have started another run is in the old one's caves.
            if (fresh || Fallen.inDescent(player)) {
                begin(player);
            }
        } else if (!player.isSpectator() && worldOf(player) == Descent.MAIN_WORLD) {
            // The others may have gone on and closed the rest room they left the game in.
            for (int i = 0; i < Descent.LAYERS; i++) {
                if (state(server).isClosed(Descent.MAIN_WORLD, i) && player.getY() >= plan(server).rest(i).leftBelow()
                        && player.getY() < Descent.restTop(i)) {
                    toRest(player, i);
                    return;
                }
            }
        }
    }

    /** A fresh character, at the top of the run, or where the others last had a rest. */
    static void begin(ServerPlayer player) {
        Fallen.standUp(player);
        player.getInventory().clearContent();
        // As in Noita: a plain bolt staff and one with bombs. The numbers are ours.
        player.getInventory().add(staff("spark_bolt", "spark_bolt"));
        player.getInventory().add(staff("bomb"));
        player.removeAllEffects();
        player.clearFire();
        Hearts.apply(player);
        player.setHealth(player.getMaxHealth());
        toLastStop(player);
        RunOverPayload.send(player, false, false, Tally.NONE);
    }

    private static ItemStack staff(String... spells) {
        ItemStack stack = new ItemStack(ModItems.staff(StaffTier.APPRENTICE));
        stack.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(List.of(spells)));
        return stack;
    }

    /** Side by side: 0, then 2 blocks to either side, then 4, as far as the ground is level. */
    public static void toStart(ServerPlayer player) {
        int i = Math.max(0, player.level().getServer().getPlayerList().getPlayers().indexOf(player));
        int off = (i + 1) / 2 % 7 * (i % 2 == 0 ? 2 : -2);
        move(player, Descent.START_X, Descent.GROUND, Descent.START_Z + off);
    }

    /**
     * To the main world's rest room below a layer, or, once that is closed, into the shaft behind it. As in Noita the ways
     * down of every parallel world lead there too.
     */
    public static void toRest(ServerPlayer player, int rest) {
        MinecraftServer server = player.level().getServer();
        RestRoom room = plan(server).rest(rest);
        if (state(server).isClosed(Descent.MAIN_WORLD, rest)) {
            move(player, (RestRoom.SHAFT_X0 + RestRoom.SHAFT_X1) / 2, room.leftBelow() - 2, RestRoom.MID_Z);
            lookAround(player);
            return;
        }
        prepare(server, Descent.MAIN_WORLD, room);
        state(server).reached(rest);
        move(player, RestRoom.ARRIVE_X, room.arriveY(), RestRoom.MID_Z);
    }

    static void prepare(MinecraftServer server, int world, RestRoom room) {
        if (state(server).prepare(world, room.layer())) {
            RestRooms.furnish(server, level(server), world, room);
            Gods.prepared(server, world, room);
        }
    }

    public static void toLastStop(ServerPlayer player) {
        int deepest = state(player.level().getServer()).deepest();
        if (deepest < 0) {
            toStart(player);
        } else {
            toRest(player, deepest);
        }
    }

    public static void move(ServerPlayer player, int x, int y, int z) {
        move(player, Descent.MAIN_WORLD, x, y, z);
    }

    public static void move(ServerPlayer player, int world, int x, int y, int z) {
        MinecraftServer server = player.level().getServer();
        Vec3 to = at(server, world, x, y, z);
        player.stopRiding();
        player.teleportTo(level(server), to.x, to.y, to.z, Set.of(), FACING, 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    /** Turns someone who is about to drop into a cave to where it goes on furthest from the place they will land on. */
    public static void lookAround(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 from = player.getEyePosition();
        Vec3 ground = clip(level, player, from, from.add(0, -LANDING, 0));
        Vec3 eye = ground.add(0, player.getEyeHeight(), 0);
        float best = FACING;
        double furthest = 0;
        for (int i = 0; i < 8; i++) {
            float yaw = FACING + 45 * i;
            double free = clip(level, player, eye, eye.add(Vec3.directionFromRotation(0, yaw).scale(SIGHT))).distanceTo(eye);
            // The first is the way the descent runs: only something clearly better turns them.
            if (free > furthest + 2) {
                furthest = free;
                best = yaw;
            }
        }
        player.teleportTo(level, player.getX(), player.getY(), player.getZ(), Set.of(), Mth.wrapDegrees(best), 0.0F, true);
    }

    private static Vec3 clip(ServerLevel level, ServerPlayer player, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
    }

    /** Everyone alive in the current run, in any of its worlds. Players in an older run's caves, or in another dimension, are not. */
    static List<ServerPlayer> players(MinecraftServer server) {
        int slot = state(server).slot();
        return level(server).players().stream()
                .filter(p -> p.isAlive() && !p.isSpectator() && Descent.slotAt(p.blockPosition().getZ()) == slot).toList();
    }

    private static void tick(MinecraftServer server) {
        if (!active(server)) {
            return;
        }
        List<ServerPlayer> players = players(server);
        if (Ending.tick(server, players) && !state(server).isOver()) {
            return;
        }
        Fallen.tick(server, players);
        if (players.isEmpty()) {
            return;
        }
        Spawner.tick(server, players);
        for (ServerPlayer player : players) {
            int rest = portalAt(server, worldOf(player), player.position());
            if (rest >= 0) {
                throughPortal(player, rest);
            }
        }
        Curse.tick(server, players);
        WormCrystals.tick(server, players);
        Gods.tick(server, players);
        if (server.getTickCount() % GUARD_TICKS == 0) {
            keepOut(server, players);
        }
        if (server.getTickCount() % CLOSE_CHECK_TICKS == 0) {
            players(server).forEach(Runs::showArea);
            players(server).forEach(Runs::comeIn);
            closeBehind(server, players(server));
        }
        if (server.getTickCount() % FORGET_TICKS == 0) {
            Set<Integer> needed = worlds(players(server), KEEP_REACH);
            needed.add(Descent.MAIN_WORLD);
            generator(server).keepOnly(state(server).slot(), needed);
        }
    }

    /** A parallel world's rest room is reached from below, up its shaft. It is made for the first who does. */
    private static void comeIn(ServerPlayer player) {
        int world = worldOf(player);
        double x = player.getX() - Descent.originX(world);
        if (world == Descent.MAIN_WORLD || x < RestRoom.X0 || x >= RestRoom.SHAFT_X1) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        for (int i = 0; i < Descent.LAYERS; i++) {
            RestRoom room = plan(server, world).rest(i);
            if (player.getY() >= room.leftBelow() && player.getY() < room.highest()) {
                prepare(server, world, room);
            }
        }
    }

    /** As in Noita the game says where you are when you get somewhere else. */
    private static void showArea(ServerPlayer player) {
        Area area = Area.at(player.getY());
        RunPerks.enter(player, area);
        RunState state = state(player.level().getServer());
        state.count(state.tally().at(player.blockPosition().getY()));
        if (Descent.inGap(player.getBlockX())) {
            return; // nowhere, until they are through
        }
        int world = worldOf(player);
        if (!(area.id() + world).equals(AREAS.put(player.getUUID(), area.id() + world))) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 40, 20));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(area.nameIn(world))));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        }
    }

    /** The rest room that a portal at this place leads to, or -1. */
    private static int portalAt(MinecraftServer server, int world, Vec3 pos) {
        for (int i = 0; i < Descent.LAYERS; i++) {
            if (pos.y < Descent.layerBottom(i) || pos.y >= Descent.layerTop(i)) {
                continue;
            }
            for (Spot p : plan(server, world).layer(i).portals()) {
                Vec3 middle = at(server, world, p.x(), p.y(), p.z());
                if (Math.abs(pos.x - middle.x) < 1.5 && Math.abs(pos.z - middle.z) < 1.5
                        && pos.y > middle.y - 1.2 && pos.y < middle.y + 0.3) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static void throughPortal(ServerPlayer player, int rest) {
        teleportSound(player);
        toRest(player, rest);
        teleportSound(player);
    }

    static void teleportSound(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Rest rooms are safe: whatever flies up the shaft of an open one is thrown back down before it is in. */
    private static void keepOut(MinecraftServer server, List<ServerPlayer> players) {
        for (int world : worlds(players, 0)) {
            openNear(server, world, players).forEach(room -> keepOut(server, world, room));
        }
    }

    /** The rest rooms of a world that somebody is in or near, and that have not closed. */
    static List<RestRoom> openNear(MinecraftServer server, int world, List<ServerPlayer> players) {
        return IntStream.range(0, Descent.LAYERS).filter(i -> !state(server).isClosed(world, i))
                .mapToObj(plan(server, world)::rest).filter(room -> players.stream().anyMatch(p -> worldOf(p) == world
                        && Math.abs(p.getY() - room.floor()) < GUARD_REACH)).toList();
    }

    private static void keepOut(MinecraftServer server, int world, RestRoom room) {
        AABB inside = new AABB(at(server, world, RestRoom.X0, room.leftBelow() - 1, RestRoom.Z0),
                at(server, world, RestRoom.SHAFT_X1, room.highest(), RestRoom.Z1));
        for (ArcanaEnemy enemy : level(server).getEntitiesOfClass(ArcanaEnemy.class, inside, e -> !e.kind().guards())) {
            Vec3 below = at(server, world, (RestRoom.SHAFT_X0 + RestRoom.SHAFT_X1) / 2, room.leftBelow() - 6, RestRoom.MID_Z);
            enemy.snapTo(below.x, below.y, below.z, enemy.getYRot(), enemy.getXRot());
            enemy.setDeltaMovement(0, -0.6, 0);
        }
    }

    /**
     * A rest room's way out falls shut once someone has left it and nobody is in it or above it any more. The main world's
     * wait for players in every world, because the ways down of all of them lead there.
     */
    static void closeBehind(MinecraftServer server, List<ServerPlayer> players) {
        for (int world : worlds(players, 0)) {
            boolean main = world == Descent.MAIN_WORLD;
            List<ServerPlayer> here = main ? players : players.stream().filter(p -> worldOf(p) == world).toList();
            for (int i = 0; i < Descent.LAYERS; i++) {
                RestRoom room = plan(server, world).rest(i);
                if (!state(server).isClosed(world, i) && (main || state(server).isPrepared(world, i))
                        && here.stream().allMatch(p -> p.getY() < room.leftBelow())) {
                    close(server, world, room, here);
                }
            }
        }
    }

    private static void close(MinecraftServer server, int world, RestRoom room, List<ServerPlayer> players) {
        ServerLevel level = level(server);
        state(server).close(world, room.layer());
        Allies.leftRestRoom(players); // a perk may send them someone
        RestRooms.clear(server, level, world, room);
        int[] gate = room.gate();
        for (BlockPos pos : BlockPos.betweenClosed(block(server, world, gate[0], gate[1], gate[2]),
                block(server, world, gate[3] - 1, gate[4] - 1, gate[5] - 1))) {
            level.setBlock(pos, WorldBlocks.state(Mat.BRICK), Block.UPDATE_CLIENTS);
        }
        Vec3 gap = at(server, world, RestRoom.SHAFT_X0, room.ledgeY() + 1, RestRoom.MID_Z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, WorldBlocks.state(Mat.BRICK)),
                gap.x, gap.y, gap.z, 120, 0.4, 1.5, 1.5, 0.1);
        level.playSound(null, BlockPos.containing(gap), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
    }
}
