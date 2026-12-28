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
    /** Stands for "this row has no colour", so that answer is remembered too. */
    private static final int[] NONE = new int[0];

    private static final Map<List<String>, int[]> BY_ROW = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<String>, int[]> eldest) {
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
    public static synchronized int[] of(ItemStack stack) {
        StaffData data = stack.get(ModComponents.STAFF_DATA);
        if (data == null || data.spells().isEmpty() || stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
            return null;
        }
        int[] ramp = BY_ROW.get(data.spells());
        if (ramp == null) {
            ramp = CrystalColour.ramp(Spells.deck(data.spells()));
            BY_ROW.put(data.spells(), ramp == null ? NONE : ramp);
        }
        return ramp == NONE ? null : ramp;
    }
}
