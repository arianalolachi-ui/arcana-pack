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
                    new Row(18, EnemyType.SAPPER, 1, 1),
                    new Row(18, EnemyType.SCATTERGUNNER, 1, 1)));

    private static final List<List<Row>> BIG = List.of(
            List.of(new Row(65, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(12, EnemyType.CAUSTIC_BLOAT, 1, 1),
                    new Row(8, EnemyType.BROOD_BLOAT, 1, 1),
                    new Row(8, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(35, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(45, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(20, EnemyType.GLOAMWING, 1, 1),
                    new Row(20, EnemyType.CINDERFLY, 2, 4),
                    new Row(10, EnemyType.BLIGHT_BLOAT, 1, 2),
                    new Row(9, EnemyType.SCORCHSKULL, 1, 1),
                    new Row(8, EnemyType.KILNWASP, 1, 1),
                    new Row(55, EnemyType.CINDER_ADEPT, 1, 1)));

    private EnemyTable() {
    }

    /** What waits there, or null for nothing. */
    public static Group at(int layer, Spot spot) {
        if (spot.kind() == Spot.Kind.STAFF) {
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
