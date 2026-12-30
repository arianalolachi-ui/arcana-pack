package dev.arcana.staves.cast;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Light that moves with something: an invisible light block goes with it from place to place, only through air. Who has
 * a light asks for it every tick; one nobody asks for any more goes out. At most {@link #MOST} at once.
 */
final class Glow {

    private static final int MOST = 24;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final class Lamp {
        private ServerLevel level;
        /** Where its block is, or null while there is no air for it. */
        private BlockPos pos;
        private boolean wanted;
    }

    private static final Map<Object, Lamp> LAMPS = new HashMap<>();

    private Glow() {
    }

    /** @param brightness 1 to 15 */
    static void at(Object who, ServerLevel level, Vec3 at, int brightness) {
        Lamp lamp = LAMPS.get(who);
        if (lamp == null) {
            if (LAMPS.size() >= MOST) {
                return;
            }
            lamp = new Lamp();
            LAMPS.put(who, lamp);
        }
        lamp.wanted = true;
        BlockPos pos = BlockPos.containing(at);
        if (lamp.level == level && pos.equals(lamp.pos) && level.getBlockState(pos).is(Blocks.LIGHT)) {
            return;
        }
        BlockPos old = lamp.pos;
        ServerLevel from = lamp.level;
        lamp.level = level;
        lamp.pos = null;
        if (level.isLoaded(pos) && level.getBlockState(pos).isAir()) {
            // The new one first, so that it doesn't flicker.
            level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, brightness), FLAGS);
            lamp.pos = pos;
        }
        out(from, old);
    }

    /** At the end of a tick: puts out what nobody asked for. */
    static void tick() {
        LAMPS.values().removeIf(lamp -> {
            if (!lamp.wanted) {
                out(lamp.level, lamp.pos);
                return true;
            }
            lamp.wanted = false;
            return false;
        });
    }

    /** Before the world is saved for the last time. */
    static void clear() {
        LAMPS.values().forEach(lamp -> out(lamp.level, lamp.pos));
        LAMPS.clear();
    }

    private static void out(ServerLevel level, BlockPos pos) {
        if (pos != null && level.getBlockState(pos).is(Blocks.LIGHT)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }
}
