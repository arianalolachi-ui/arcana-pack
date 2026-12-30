package dev.arcana.world.run;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.perks.state.Allies;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    /** The area each player was last seen in. Not worth saving. */
    private static final Map<UUID, String> AREAS = new HashMap<>();

    private Runs() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Runs::tick);
        ServerPlayerEvents.LEAVE.register(player -> AREAS.remove(player.getUUID()));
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

    public static RunPlan plan(MinecraftServer server) {
        return plan(server, state(server).slot());
    }

    static RunPlan plan(MinecraftServer server, int slot) {
        return ((DescentGenerator) level(server).getChunkSource().getGenerator()).plan(slot);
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
        state(server).next();
        PerkManager.newRun(server, plan(server).seed());
        List.copyOf(server.getPlayerList().getPlayers()).forEach(Runs::begin);
    }

    /** A fresh character at the top of the run. */
    static void begin(ServerPlayer player) {
        Fallen.standUp(player);
        player.getInventory().clearContent();
        // As in Noita: a plain bolt staff and one with bombs. The numbers are ours.
        player.getInventory().add(staff("spark_bolt", "spark_bolt"));
        player.getInventory().add(staff("bomb"));
        player.removeAllEffects();
        player.clearFire();
        Gold.spend(player, Gold.get(player));
        Hearts.apply(player);
        player.setHealth(player.getMaxHealth());
        toStart(player);
        RunOverPayload.send(player, false, Tally.NONE);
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

    /** To the rest room below a layer, or, once that is closed, into the shaft behind it. */
    public static void toRest(ServerPlayer player, int rest) {
        MinecraftServer server = player.level().getServer();
        RestRoom room = plan(server).rest(rest);
        if (state(server).isClosed(rest)) {
            move(player, (RestRoom.SHAFT_X0 + RestRoom.SHAFT_X1) / 2, room.leftBelow() - 2, RestRoom.MID_Z);
            return;
        }
        if (state(server).prepare(rest)) {
            RestRooms.furnish(server, level(server), room);
        }
        state(server).reached(rest);
        move(player, RestRoom.ARRIVE_X, room.floor(), RestRoom.MID_Z);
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
        MinecraftServer server = player.level().getServer();
        Vec3 to = at(server, x, y, z);
        player.stopRiding();
        player.teleportTo(level(server), to.x, to.y, to.z, Set.of(), FACING, 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    /** Everyone alive in the current run. Players in an older run's caves, or in another dimension, are not. */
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
        Fallen.tick(server, players);
        if (players.isEmpty()) {
            return;
        }
        RunPlan plan = plan(server);
        Spawner.tick(server, plan, players);
        for (ServerPlayer player : players) {
            int rest = portalAt(server, plan, player.position());
            if (rest >= 0) {
                throughPortal(player, rest);
            }
        }
        if (server.getTickCount() % GUARD_TICKS == 0) {
            for (int i = 0; i <= state(server).deepest(); i++) {
                if (!state(server).isClosed(i)) {
                    keepOut(server, plan.rest(i));
                }
            }
        }
        if (server.getTickCount() % CLOSE_CHECK_TICKS == 0) {
            players(server).forEach(Runs::showArea);
            closeBehind(server, plan, players(server));
        }
    }

    /** As in Noita the game says where you are when you get somewhere else. */
    private static void showArea(ServerPlayer player) {
        Area area = Area.at(player.getY());
        RunPerks.enter(player, area);
        RunState state = state(player.level().getServer());
        state.count(state.tally().at(player.blockPosition().getY()));
        if (!area.id().equals(AREAS.put(player.getUUID(), area.id()))) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 40, 20));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(area.name())));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        }
    }

    /** The rest room that a portal at this place leads to, or -1. */
    private static int portalAt(MinecraftServer server, RunPlan plan, Vec3 pos) {
        for (int i = 0; i < Descent.LAYERS; i++) {
            if (pos.y < Descent.layerBottom(i) || pos.y >= Descent.layerTop(i)) {
                continue;
            }
            for (Spot p : plan.layer(i).portals()) {
                Vec3 middle = at(server, p.x(), p.y(), p.z());
                if (Math.abs(pos.x - middle.x) < 1.5 && Math.abs(pos.z - middle.z) < 1.5
                        && pos.y > middle.y - 1.2 && pos.y < middle.y + 0.3) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static void throughPortal(ServerPlayer player, int rest) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.8F);
        toRest(player, rest);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.1F);
    }

    /** Rest rooms are safe: whatever flies up the shaft of an open one is thrown back down before it is in. */
    private static void keepOut(MinecraftServer server, RestRoom room) {
        AABB inside = new AABB(at(server, RestRoom.X0, room.leftBelow() - 1, RestRoom.Z0),
                at(server, RestRoom.SHAFT_X1, room.floor() + RestRoom.HALL_HEIGHT, RestRoom.Z1));
        for (ArcanaEnemy enemy : level(server).getEntitiesOfClass(ArcanaEnemy.class, inside)) {
            Vec3 below = at(server, (RestRoom.SHAFT_X0 + RestRoom.SHAFT_X1) / 2, room.leftBelow() - 6, RestRoom.MID_Z);
            enemy.snapTo(below.x, below.y, below.z, enemy.getYRot(), enemy.getXRot());
            enemy.setDeltaMovement(0, -0.6, 0);
        }
    }

    /** A rest room's way out falls shut once someone has left it and nobody is in it or above it any more. */
    static void closeBehind(MinecraftServer server, RunPlan plan, List<ServerPlayer> players) {
        for (int i = 0; i < Descent.LAYERS; i++) {
            int line = plan.rest(i).leftBelow();
            if (!state(server).isClosed(i) && !players.isEmpty() && players.stream().allMatch(p -> p.getY() < line)) {
                close(server, plan.rest(i));
            }
        }
    }

    private static void close(MinecraftServer server, RestRoom room) {
        ServerLevel level = level(server);
        state(server).close(room.layer());
        players(server).forEach(Allies::leftRestRoom); // a perk may send them someone
        int floor = room.floor();
        RestRooms.clear(server, level, room);
        for (BlockPos pos : BlockPos.betweenClosed(block(server, RestRoom.X1, floor, RestRoom.WAY_Z0),
                block(server, RestRoom.SHAFT_X0 - 1, floor + RestRoom.WAY_HEIGHT - 1, RestRoom.WAY_Z1 - 1))) {
            level.setBlock(pos, WorldBlocks.state(Mat.BRICK), Block.UPDATE_CLIENTS);
        }
        Vec3 gap = at(server, RestRoom.SHAFT_X0, floor + 2, RestRoom.MID_Z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, WorldBlocks.state(Mat.BRICK)),
                gap.x, gap.y, gap.z, 120, 0.4, 1.5, 1.5, 0.1);
        level.playSound(null, BlockPos.containing(gap), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
    }
}
