package dev.arcana.staves.engine;

import java.util.List;

/**
 * A staff as it lies in the world, made by {@link StaffGenerator}.
 *
 * @param look       which staff it looks like: the tier whose stats are closest to its own
 * @param row        ids of the spells in its slots
 * @param alwaysCast ids of the spells it casts with every shot
 * @param rare       one of the few that are far better than their depth
 */
public record FoundStaff(StaffTier look, StaffStats stats, List<String> row, List<String> alwaysCast, boolean rare) {

    public FoundStaff {
        row = List.copyOf(row);
        alwaysCast = List.copyOf(alwaysCast);
    }
}
