package dev.arcana.world.run;

import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.world.engine.Bottom;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.rest.Pickup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The end of a won run, as in Noita (docs/DESIGN.md section 7). The boss sleeps over the Quintessence at the bottom of the
 * main world. Taking that wakes it; beating it opens a portal to the last chamber; whoever brings the Quintessence to the
 * machine there wins for everyone, and all of it turns to gold.
 */
public final class Ending {

    /** How far it has come, saved with the run. */
    enum Stage { UNTOUCHED, ASLEEP, AWAKE, BEATEN, WON }

    /** How near the machine it has to be brought. */
    private static final double REACH = 3;
    private static final int LOOK_TICKS = 20;
    /** From the boss's end to the portal. */
    private static final int PORTAL_TICKS = 60;
    private static final int GILD_TICKS = 90;
    private static final int GILD_REACH = 42;
    private static final int REWARD_PILES = 8;
    private static final int REWARD_EACH = 125;

    /** Not worth saving: after a restart they begin again. */
    private static int portalIn;
    private static int gilded;

    private Ending() {
    }

    static void init() {
        BossFight.DEFEATED.register((level, boss, home) -> beaten(level.getServer(), home));
    }

    static void newRun() {
        portalIn = PORTAL_TICKS;
        gilded = 0;
    }

    public static boolean carries(ServerPlayer player) {
        return player.getInventory().countItem(WorldItems.QUINTESSENCE) > 0;
    }

    /** Whoever dies or leaves while others play on has to leave it to them: it turns up again, see {@link #keepInPlay}. */
    static void takeFrom(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(WorldItems.QUINTESSENCE)) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    /** True once the run is won and all that is left is to watch: nobody dies any more. */
    static boolean tick(MinecraftServer server, List<ServerPlayer> players) {
        RunState state = Runs.state(server);
        switch (state.stage()) {
            case UNTOUCHED -> {
                int in = Runs.plan(server).rest(Descent.LAYERS - 1).leftBelow();
                if (players.stream().anyMatch(p -> p.getY() < in && Runs.worldOf(p) == Descent.MAIN_WORLD)) {
                    furnish(server);
                    state.reach(Stage.ASLEEP);
                }
            }
            case ASLEEP -> {
            }
            case AWAKE -> {
                if (server.getTickCount() % LOOK_TICKS == 0) {
                    keepInPlay(server, players);
                }
            }
            case BEATEN -> {
                if (server.getTickCount() % LOOK_TICKS == 0) {
                    keepInPlay(server, players);
                }
                portal(server, players);
                Vec3 machine = Runs.at(server, Bottom.MACHINE_X, Bottom.MACHINE_Y, Bottom.MID_Z);
                for (ServerPlayer player : players) {
                    if (carries(player) && player.position().distanceTo(machine) < REACH) {
                        win(player);
                        return true;
                    }
                }
            }
            case WON -> {
                if (!state.isOver()) {
                    gild(server);
                }
                return true;
            }
        }
        return false;
    }

    private static Vec3 home(MinecraftServer server) {
        return Runs.at(server, Bottom.MID_X, Bottom.HOME_Y, Bottom.MID_Z);
    }

    private static void furnish(MinecraftServer server) {
        ServerLevel level = Runs.level(server);
        BossFight.place(level, home(server), 0);
        put(level, Runs.at(server, Bottom.MID_X, Bottom.DECK + 1, Bottom.MID_Z));
    }

    /** As in Noita something waits for the winners. Gold on the ground doesn't last, so it comes with the first of them. */
    private static void reward(MinecraftServer server) {
        ServerLevel level = Runs.level(server);
        for (int i = 0; i < REWARD_PILES; i++) {
            GoldNugget.drop(level, Runs.at(server, Bottom.REWARD_X + i % 4, Bottom.VAULT_FLOOR + 1, Bottom.MID_Z - 6 - i / 4), REWARD_EACH);
        }
    }

    private static void put(ServerLevel level, Vec3 at) {
        level.addFreshEntity(Pickup.found(level, new ItemStack(WorldItems.QUINTESSENCE), at));
    }

    /** Someone has picked it up. Only the first time that wakes the boss and brings down part of the room. */
    public static void taken(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        RunState state = Runs.state(server);
        if (!Runs.active(server) || state.stage() != Stage.ASLEEP) {
            return;
        }
        state.reach(Stage.AWAKE);
        ServerLevel level = Runs.level(server);
        BossFight.wake(level, home(server));
        for (int[] b : Bottom.loose()) {
            BlockPos pos = Runs.block(server, b[0], b[1], b[2]);
            BlockState was = level.getBlockState(pos);
            level.setBlockAndUpdate(pos, WorldBlocks.state(Mat.AIR));
            if (!was.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.05);
            }
        }
        // Lava is slow by itself: this is how it looks once it has come all the way down.
        BlockState falling = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        for (int[] b : Bottom.falls()) {
            level.setBlockAndUpdate(Runs.block(server, b[0], b[1], b[2]), falling);
        }
        level.playSound(null, BlockPos.containing(home(server)), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 5.0F, 0.5F);
    }

    private static void beaten(MinecraftServer server, Vec3 home) {
        RunState state = Runs.state(server);
        if (Runs.active(server) && state.stage() == Stage.AWAKE && Descent.slotAt((int) Math.floor(home.z)) == state.slot()) {
            portalIn = PORTAL_TICKS;
            state.count(state.tally().kill());
            state.reach(Stage.BEATEN);
        }
    }

    private static boolean in(ServerPlayer player, boolean vault) {
        return Runs.worldOf(player) == Descent.MAIN_WORLD
                && (vault ? Bottom.inVault(player.getY()) : Bottom.inArena(player.getY()));
    }

    /**
     * The run can't be won without it, so there is always one: with someone alive, or lying where someone alive can get to
     * it. Whatever became of it (its bearer died or left, or threw it into the lava), it comes back.
     */
    private static void keepInPlay(MinecraftServer server, List<ServerPlayer> players) {
        if (players.stream().anyMatch(Ending::carries)) {
            return;
        }
        boolean vault = players.stream().noneMatch(p -> in(p, false)) && players.stream().anyMatch(p -> in(p, true));
        Vec3 place = vault ? Runs.at(server, Bottom.VAULT_ARRIVE_X + 3, Bottom.VAULT_FLOOR, Bottom.MID_Z)
                : Runs.at(server, Bottom.BACK_X, Bottom.DECK, Bottom.MID_Z);
        ServerLevel level = Runs.level(server);
        if (players.stream().noneMatch(p -> in(p, vault)) || !level.isPositionEntityTicking(BlockPos.containing(place))) {
            return;
        }
        AABB everywhere = new AABB(Runs.at(server, 0, Bottom.BOTTOM, 0), Runs.at(server, Descent.WIDTH, Bottom.TOP, Descent.DEPTH));
        level.getEntitiesOfClass(ItemEntity.class, everywhere, e -> e.getItem().is(WorldItems.QUINTESSENCE)).forEach(ItemEntity::discard);
        boolean there = false;
        for (Pickup p : level.getEntitiesOfClass(Pickup.class, everywhere, p -> p.stack().is(WorldItems.QUINTESSENCE))) {
            if (vault && !Bottom.inVault(p.getY())) {
                p.discard();
            } else {
                there = true;
            }
        }
        if (!there) {
            put(level, place);
            level.playSound(null, BlockPos.containing(place), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 1.2F);
            players.forEach(p -> p.sendOverlayMessage(Component.literal("The Quintessence is back.")));
        }
    }

    private static void portal(MinecraftServer server, List<ServerPlayer> players) {
        ServerLevel level = Runs.level(server);
        BlockPos middle = Runs.block(server, Bottom.MID_X, Bottom.DECK, Bottom.MID_Z);
        if (portalIn > 0) {
            if (--portalIn == 0 && !level.getBlockState(middle).equals(WorldBlocks.state(Mat.PORTAL))) {
                BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))
                        .forEach(pos -> level.setBlockAndUpdate(pos, WorldBlocks.state(Mat.PORTAL)));
                level.playSound(null, middle, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 2.0F, 1.0F);
            }
            return;
        }
        for (ServerPlayer player : players) {
            double dx = player.getX() - middle.getX() - 0.5;
            double dz = player.getZ() - middle.getZ() - 0.5;
            if (Math.abs(dx) < 1.5 && Math.abs(dz) < 1.5 && Math.abs(player.getY() - middle.getY()) < 1.2) {
                Runs.teleportSound(player);
                Runs.move(player, Bottom.VAULT_ARRIVE_X, Bottom.VAULT_FLOOR, Bottom.MID_Z);
                if (Runs.state(server).prepare(Descent.MAIN_WORLD, Descent.LAYERS)) {
                    reward(server);
                }
                Runs.teleportSound(player);
            }
        }
    }

    private static void win(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        takeFrom(player);
        gilded = 0;
        Runs.state(server).reach(Stage.WON);
        Vec3 top = Runs.at(server, Bottom.MACHINE_X, Bottom.MACHINE_Y + 2, Bottom.MID_Z);
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 200, 0.6, 1.5, 0.6, 0.15);
        level.playSound(null, BlockPos.containing(top), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 3.0F, 0.8F);
        server.getPlayerList().broadcastSystemMessage(Component.literal(player.getName().getString()
                + " has brought the Quintessence to the Athanor."), false);
    }

    /** Gold runs outwards from the machine over everything that can be seen, then the run is over. */
    private static void gild(MinecraftServer server) {
        ServerLevel level = Runs.level(server);
        BlockPos middle = Runs.block(server, Bottom.MACHINE_X, Bottom.MACHINE_Y, Bottom.MID_Z);
        double from = gilded * (double) GILD_REACH / GILD_TICKS;
        double to = ++gilded * (double) GILD_REACH / GILD_TICKS;
        int reach = (int) Math.ceil(to);
        int up = Math.min(reach, Bottom.VAULT_TOP - Bottom.MACHINE_Y);
        BlockState gold = WorldBlocks.state(Mat.WORK_GOLD);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, -Math.min(reach, 8), -Math.min(reach, 20)),
                middle.offset(reach, up, Math.min(reach, 20)))) {
            double far = Math.sqrt(pos.distSqr(middle));
            if (far < from || far >= to) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.equals(gold) && !state.equals(WorldBlocks.state(Mat.ATHANOR))
                    && !state.equals(WorldBlocks.state(Mat.HALL_LAMP)) && open(level, pos)) {
                level.setBlock(pos, gold, Block.UPDATE_CLIENTS);
            }
        }
        if (gilded >= GILD_TICKS) {
            Fallen.win(server);
        }
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (level.getBlockState(pos.relative(d)).isAir()) {
                return true;
            }
        }
        return false;
    }

    /** Whether there is still a stone ahead that could wake the dead. */
    static boolean restRoomsLeft(MinecraftServer server) {
        return !Runs.state(server).isClosed(Descent.MAIN_WORLD, Descent.LAYERS - 1);
    }

    /** For testing: onto the bridge, in front of the platform. */
    public static void toBridge(ServerPlayer player) {
        Runs.move(player, RestRoom.SHAFT_X0 + 2, Bottom.LOW, Bottom.MID_Z);
    }
}
