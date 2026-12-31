package dev.arcana.world.run;

import dev.arcana.staves.rules.BigMessage;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.RestRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Under every rest room's shop, in a closed chamber, a crystal keeps worms away for as long as it is whole. As in Noita. */
public final class WormCrystals {

    /** How far it reaches, in blocks: Noita's 750 pixels at the scale of our layers. */
    static final double REACH = 58.0;
    /** Who is this close hears of its end. */
    private static final double NOTICED = 24.0;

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

    /** The block is gone, whatever broke it. */
    public static void broken(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (level != Runs.level(server) || !Runs.active(server) || Descent.slotAt(pos.getZ()) != Runs.state(server).slot()) {
            return;
        }
        int world = Descent.worldAt(pos.getX());
        for (int i = 0; i < Descent.LAYERS; i++) {
            if (BlockPos.containing(middle(server, world, i)).equals(pos) && Runs.state(server).breakCrystal(world, i)) {
                Vec3 at = Vec3.atCenterOf(pos);
                if (Runs.players(server).stream().anyMatch(p -> p.position().distanceTo(at) < NOTICED)) {
                    BigMessage.show(Runs.players(server), "The worm crystal has shattered! You feel less safe...");
                }
            }
        }
    }
}
