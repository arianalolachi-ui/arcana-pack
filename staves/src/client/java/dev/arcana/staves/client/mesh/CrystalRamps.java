package dev.arcana.staves.client.mesh;

import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.CrystalColour;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The crystal colours of the staves in view, remembered per spell row: the rule (engine/CrystalColour) runs once when
 * a row is first seen, and each frame only looks the row up. Every shot replaces the staff's data but not its row, so
 * casting doesn't work anything out again either.
 */
public final class CrystalRamps {

    /** Rows remembered; the one not seen for longest goes first. */
    private static final int KEEP = 128;
    /** One row's colours, for the crystal and for metal that follows it; both null when the row has no colour. */
    private record Colours(int[] crystal, int[] metal) {
    }

    private static final Colours NONE = new Colours(null, null);

    private static final Map<List<String>, Colours> BY_ROW = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<String>, Colours> eldest) {
            return size() > KEEP;
        }
    };

    private CrystalRamps() {
    }

    /**
     * The colours for this staff's crystal, bottom to top ({@link CrystalColour#RAMP} of 0xRRGGBB); the same array as
     * long as the row stays the same, so callers can compare by identity. Null to keep the crystal's own colour: an
     * empty row, a row with no coloured spell, or a staff wearing a skin (skins keep their own crystal).
     */
    public static int[] of(ItemStack stack) {
        return colours(stack).crystal();
    }

    /** The same for metal that follows the crystal ({@link CrystalColour#metalRamp}): same rules, same identity. */
    public static int[] metalOf(ItemStack stack) {
        return colours(stack).metal();
    }

    private static synchronized Colours colours(ItemStack stack) {
        StaffData data = stack.get(ModComponents.STAFF_DATA);
        if (data == null || data.spells().isEmpty() || stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
            return NONE;
        }
        return BY_ROW.computeIfAbsent(data.spells(), row -> new Colours(CrystalColour.ramp(Spells.deck(row)),
                CrystalColour.metalRamp(Spells.deck(row))));
    }
}
