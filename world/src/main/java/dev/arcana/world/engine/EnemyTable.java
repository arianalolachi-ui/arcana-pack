package dev.arcana.world.engine;

import dev.arcana.bestiary.engine.EnemyType;

import java.util.List;

/**
 * Which enemies wait at a {@link Spot}. As in Noita every layer has a weighted table for ordinary and one for big spots,
 * the spot's own seed decides, and a roll can come up empty. The weights are ours.
 */
public final class EnemyTable {

    /** @param type null for nothing */
    record Row(double weight, EnemyType type, int min, int max) {
    }

    /** {@code count} of one kind, standing together. */
    public record Group(EnemyType type, int count) {
    }

    private static final List<List<Row>> SMALL = List.of(
            List.of(new Row(12, null, 0, 0),
                    new Row(42, EnemyType.SHAMBLER, 1, 1),
                    new Row(9, EnemyType.BLIGHT_BLOAT, 1, 1),
                    new Row(18, EnemyType.SKITTERLING, 2, 3),
                    new Row(18, EnemyType.SAPPER, 1, 1),
                    new Row(10, EnemyType.SCATTERGUNNER, 1, 1)),
            List.of(new Row(28, null, 0, 0),
                    new Row(14, EnemyType.SHAMBLER, 1, 2),
                    new Row(8, EnemyType.BLIGHT_BLOAT, 1, 1),
                    new Row(5, EnemyType.CAUSTIC_BLOAT, 1, 1),
                    new Row(14, EnemyType.GNAWER, 1, 4),
                    new Row(14, EnemyType.DUSKWING, 2, 3),
                    new Row(14, EnemyType.CINDERFLY, 1, 3),
                    new Row(6, EnemyType.KILNWASP, 1, 1),
                    new Row(14, EnemyType.SQUIB, 1, 2),
                    new Row(22, EnemyType.SKITTERLING, 2, 4),
                    new Row(6, EnemyType.STOKER, 1, 1),
                    new Row(4, EnemyType.BREWER, 1, 1),
                    new Row(18, EnemyType.SAPPER, 1, 1),
                    new Row(18, EnemyType.SCATTERGUNNER, 1, 1)),
            // Rodents in packs, raiders, ice, the first casters among them.
            List.of(new Row(10, null, 0, 0),
                    new Row(34, EnemyType.GNAWER, 2, 4),
                    new Row(26, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(12, EnemyType.SAPPER, 1, 1),
                    new Row(6, EnemyType.SQUIB, 1, 1),
                    new Row(8, EnemyType.DUSKWING, 1, 3),
                    new Row(8, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(8, EnemyType.RIMESKULL, 1, 1),
                    new Row(8, EnemyType.LONGSHOT, 1, 1),
                    new Row(8, EnemyType.RATTLER, 1, 2),
                    new Row(8, EnemyType.LOBBER, 1, 2),
                    new Row(5, EnemyType.STORM_ADEPT, 1, 1),
                    new Row(5, EnemyType.TREADHULK, 1, 1)),
            // The raiders are at home here, and hardly a place is empty.
            List.of(new Row(4, null, 0, 0),
                    new Row(16, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(14, EnemyType.SAPPER, 1, 2),
                    new Row(14, EnemyType.SQUIB, 1, 2),
                    new Row(6, EnemyType.GNAWER, 2, 3),
                    new Row(20, EnemyType.RATTLER, 1, 2),
                    new Row(20, EnemyType.LOBBER, 1, 2),
                    new Row(14, EnemyType.LONGSHOT, 1, 1),
                    new Row(4, EnemyType.TREADHULK, 1, 2),
                    new Row(4, EnemyType.MENDER, 1, 1),
                    new Row(8, EnemyType.WARCALLER, 1, 1)),
            // Quiet, then insects and things that spit poison.
            List.of(new Row(32, null, 0, 0),
                    new Row(8, EnemyType.CINDERFLY, 2, 4),
                    new Row(6, EnemyType.KILNWASP, 1, 1),
                    new Row(18, EnemyType.SKITTERLING, 3, 5),
                    new Row(12, EnemyType.BLIGHT_BLOAT, 1, 2),
                    new Row(8, EnemyType.SAPPER, 1, 1),
                    new Row(8, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(4, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(24, EnemyType.MIREFLY, 1, 4),
                    new Row(6, EnemyType.HEXER, 1, 1),
                    new Row(10, EnemyType.THORNBELL, 1, 1),
                    new Row(4, EnemyType.LONGSHOT, 1, 1)),
            // The dead, some of them burning, acid, and whoever still works here.
            List.of(new Row(24, null, 0, 0),
                    new Row(10, EnemyType.SHAMBLER, 2, 4),
                    new Row(18, EnemyType.CAUSTIC_BLOAT, 1, 2),
                    new Row(12, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(8, EnemyType.SAPPER, 1, 2),
                    new Row(6, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(8, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(16, EnemyType.PYREBEARER, 1, 1),
                    new Row(6, EnemyType.LONGSHOT, 1, 2),
                    new Row(3, EnemyType.TORCHFRAME, 1, 2)),
            // Casters and what flies and scurries around them, dead or alive; no raiders this deep.
            List.of(new Row(20, null, 0, 0),
                    new Row(20, EnemyType.DUSKWING, 2, 4),
                    new Row(6, EnemyType.GNAWER, 3, 5),
                    new Row(20, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(14, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(6, EnemyType.CAUSTIC_BLOAT, 1, 1),
                    new Row(24, EnemyType.GRAVEGNAW, 3, 4)));

    private static final List<List<Row>> BIG = List.of(
            List.of(new Row(65, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(14, EnemyType.BREWER, 1, 1),
                    new Row(4, EnemyType.HEXER, 1, 1),
                    new Row(1, EnemyType.DELVEWORM, 1, 1),
                    new Row(12, EnemyType.CAUSTIC_BLOAT, 1, 1),
                    new Row(8, EnemyType.BROOD_BLOAT, 1, 1),
                    new Row(8, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(35, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(45, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(20, EnemyType.GLOAMWING, 1, 1),
                    new Row(8, EnemyType.BREWER, 1, 1),
                    new Row(8, EnemyType.STOKER, 1, 2),
                    new Row(20, EnemyType.CINDERFLY, 2, 4),
                    new Row(10, EnemyType.BLIGHT_BLOAT, 1, 2),
                    new Row(9, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(8, EnemyType.KILNWASP, 1, 1),
                    new Row(55, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(12, null, 0, 0),
                    new Row(45, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(22, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(12, EnemyType.GLOAMWING, 1, 1),
                    new Row(9, EnemyType.DUSKWING, 3, 4),
                    new Row(30, EnemyType.RIMESKULL, 1, 3),
                    new Row(6, EnemyType.GRITWORM, 1, 3),
                    new Row(1, EnemyType.DELVEWORM, 1, 1),
                    new Row(6, EnemyType.GORGEWORM, 1, 1),
                    new Row(16, EnemyType.CRAGBACK, 1, 1),
                    new Row(12, EnemyType.STORM_ADEPT, 1, 1),
                    new Row(14, EnemyType.RATTLER, 2, 3),
                    new Row(14, EnemyType.LOBBER, 2, 3),
                    new Row(5, EnemyType.FROST_ADEPT, 1, 1),
                    new Row(9, EnemyType.TREADHULK, 1, 1),
                    new Row(5, EnemyType.WARCALLER, 1, 2)),
            List.of(new Row(4, null, 0, 0),
                    new Row(24, EnemyType.SCATTERGUNNER, 3, 5),
                    new Row(22, EnemyType.SAPPER, 2, 3),
                    new Row(16, EnemyType.SQUIB, 2, 3),
                    new Row(26, EnemyType.RATTLER, 2, 3),
                    new Row(20, EnemyType.LOBBER, 1, 2),
                    new Row(12, EnemyType.LONGSHOT, 1, 1),
                    new Row(16, EnemyType.TREADHULK, 1, 1),
                    new Row(8, EnemyType.MENDER, 1, 1)),
            List.of(new Row(40, null, 0, 0),
                    new Row(18, EnemyType.BROOD_BLOAT, 1, 1),
                    new Row(16, EnemyType.KILNWASP, 1, 2),
                    new Row(12, EnemyType.CINDER_ADEPT, 1, 2),
                    new Row(14, EnemyType.SCATTERGUNNER, 2, 4),
                    new Row(14, EnemyType.THORNBELL, 1, 2),
                    new Row(8, EnemyType.HEXER, 1, 2),
                    new Row(16, EnemyType.MIREFLY, 3, 5),
                    new Row(10, EnemyType.RATTLER, 2, 3),
                    new Row(10, EnemyType.LOBBER, 1, 2),
                    new Row(6, EnemyType.MENDER, 1, 1),
                    new Row(8, EnemyType.WARCALLER, 1, 2),
                    new Row(8, EnemyType.TORCHFRAME, 1, 1)),
            List.of(new Row(30, null, 0, 0),
                    new Row(28, EnemyType.CINDER_ADEPT, 1, 2),
                    new Row(24, EnemyType.SCATTERGUNNER, 3, 5),
                    new Row(18, EnemyType.BROOD_BLOAT, 1, 2),
                    new Row(20, EnemyType.STORM_ADEPT, 1, 1),
                    new Row(16, EnemyType.PYREBEARER, 1, 2),
                    new Row(10, EnemyType.RATTLER, 2, 3),
                    new Row(12, EnemyType.MENDER, 1, 3),
                    new Row(12, EnemyType.TREADHULK, 1, 1)),
            List.of(new Row(16, null, 0, 0),
                    new Row(50, EnemyType.CINDER_ADEPT, 2, 3),
                    new Row(20, EnemyType.SCORCHSKULL, 2, 3),
                    new Row(14, EnemyType.GLOAMWING, 1, 1),
                    new Row(22, EnemyType.GRAVEGNAW, 3, 5),
                    new Row(6, EnemyType.STORM_ADEPT, 1, 1),
                    new Row(1, EnemyType.DELVEWORM, 1, 1)));

    private EnemyTable() {
    }

    /** What waits there, or null for nothing. */
    public static Group at(int layer, Spot spot) {
        if (spot.kind() != Spot.Kind.SMALL && spot.kind() != Spot.Kind.BIG) {
            return null;
        }
        List<Row> rows = (spot.kind() == Spot.Kind.BIG ? BIG : SMALL).get(layer);
        Rand r = new Rand(spot.seed());
        double at = r.next() * rows.stream().mapToDouble(Row::weight).sum();
        for (Row row : rows) {
            at -= row.weight;
            if (at < 0) {
                return row.type == null ? null : new Group(row.type, row.min + r.below(row.max - row.min + 1));
            }
        }
        return null;
    }
}
