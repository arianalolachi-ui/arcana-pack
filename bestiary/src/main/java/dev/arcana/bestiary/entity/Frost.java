package dev.arcana.bestiary.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Set;

/**
 * What cold makes of the materials mod's blocks, found by name: whatever is mostly water turns to ice, molten rock to rock,
 * and flames go out. Oil and strong drink don't freeze, in Noita either. Without that mod there are no such blocks.
 */
final class Frost {

    private static final String MOD = "arcana_materials";
    private static final Set<String> FREEZES = Set.of("flowing_water", "blood", "blight_sludge", "acid", "ooze", "venom");
    /** Its liquids have a fill of one to eight. */
    private static final int FULL = 8;

    private Frost() {
    }

    /**
     * What this turns into, or null if cold does nothing to it. A thin film can't become a whole block of ice, or freezing and
     * thawing would make water out of nothing: it becomes one as often as it is full, and is gone otherwise.
     *
     * @param roll 0 to 1
     */
    static BlockState freeze(BlockState state, double roll) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals(MOD)) {
            return null;
        }
        if (id.getPath().equals("flame")) {
            return Blocks.AIR.defaultBlockState();
        }
        boolean molten = id.getPath().equals("molten_rock");
        if (!molten && !FREEZES.contains(id.getPath())) {
            return null;
        }
        if (roll * FULL >= fill(state)) {
            return Blocks.AIR.defaultBlockState();
        }
        // The same rock that water makes of it.
        return molten ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.ICE.defaultBlockState();
    }

    private static int fill(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty fill && p.getName().equals("fill")) {
                return state.getValue(fill);
            }
        }
        return FULL;
    }
}
