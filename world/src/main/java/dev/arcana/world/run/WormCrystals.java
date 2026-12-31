package dev.arcana.world.run;

import dev.arcana.staves.rules.BigMessage;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.registry.WorldBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Under every rest room's shop, in a closed chamber, a crystal keeps worms away for as long as it is whole. As in Noita. */
public final class WormCrystals {

    /** How far it reaches, in blocks: Noita's 750 pixels at the scale of our layers. */
    static final double REACH = 58.0;
    /** Who is this close hears of its end. */
    private static final double NOTICED = 24.0;

    private static final int LOOKS_EVERY = 5;
    private static final int SECOND_LINE_AFTER = 70;

    /** When the message goes on: both lines together don't fit on the screen. */
    private static int secondLine = -1;

    private WormCrystals() {
    }

    /** The middle of the whole crystal that reaches this place, the nearest one, or null. Only arithmetic: worms ask every tick. */
    public static Vec3 near(ServerLevel level, Vec3 at) {
        MinecraftServer server = level.getServer();
        if (level != Runs.level(server) || !Runs.active(server)) {
            return null;
        }
        RunState state = Runs.state(server);
        int world = Descent.worldAt((int) Math.floor(at.x));
        if (Descent.slotAt((int) Math.floor(at.z)) != state.slot()) {
            return null;
        }
        Vec3 best = null;
        for (int i = 0; i < Descent.LAYERS; i++) {
            Vec3 crystal = middle(server, world, i);
            double far = crystal.distanceTo(at);
            if (far < REACH && state.hasCrystal(world, i) && !state.isClosed(world, i) && (best == null || far < best.distanceTo(at))) {
                best = crystal;
            }
        }
        return best;
    }

    private static Vec3 middle(MinecraftServer server, int world, int rest) {
        return Vec3.atCenterOf(Runs.block(server, world, RestRoom.CRYSTAL_X, new RestRoom(rest).crystalY(), RestRoom.MID_Z));
    }

    /** Looks whether one is gone, whatever broke it. */
    static void tick(MinecraftServer server, List<ServerPlayer> players) {
        if (server.getTickCount() == secondLine) {
            BigMessage.show(players, "You feel less safe...");
        }
        if (server.getTickCount() % LOOKS_EVERY != 0) {
            return;
        }
        ServerLevel level = Runs.level(server);
        for (int world : Runs.worlds(players, 0)) {
            for (RestRoom room : Runs.openNear(server, world, players)) {
                Vec3 at = middle(server, world, room.layer());
                BlockPos pos = BlockPos.containing(at);
                if (!level.isLoaded(pos) || level.getBlockState(pos).is(WorldBlocks.state(Mat.WORM_CRYSTAL).getBlock())
                        || !Runs.state(server).breakCrystal(world, room.layer())) {
                    continue;
                }
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 40, 0.3, 0.3, 0.3, 0.15);
                SoundEvents.AMETHYST_CLUSTER.breakSound().ifPresent(sound ->
                        level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 2.0F, 0.6F));
                if (players.stream().anyMatch(p -> p.position().distanceTo(at) < NOTICED)) {
                    BigMessage.show(players, "The worm crystal has shattered!");
                    secondLine = server.getTickCount() + SECOND_LINE_AFTER;
                }
            }
        }
    }
}
