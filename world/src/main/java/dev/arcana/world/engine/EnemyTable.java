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
                    new Row(18, EnemyType.SKITTERLING, 2, 3),
                    new Row(18, EnemyType.SAPPER, 1, 1),
                    new Row(10, EnemyType.SCATTERGUNNER, 1, 1)),
            List.of(new Row(28, null, 0, 0),
                    new Row(14, EnemyType.SHAMBLER, 1, 2),
                    new Row(22, EnemyType.SKITTERLING, 2, 4),
                    new Row(18, EnemyType.SAPPER, 1, 1),
                    new Row(18, EnemyType.SCATTERGUNNER, 1, 1)),
            // Vermin in packs, gunners, the first casters among them.
            List.of(new Row(10, null, 0, 0),
                    new Row(34, EnemyType.SKITTERLING, 2, 4),
                    new Row(26, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(16, EnemyType.SAPPER, 1, 1),
                    new Row(8, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(6, EnemyType.SHAMBLER, 1, 2)),
            // The raiders are at home here, and hardly a place is empty.
            List.of(new Row(4, null, 0, 0),
                    new Row(50, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(36, EnemyType.SAPPER, 1, 2),
                    new Row(6, EnemyType.SKITTERLING, 2, 3),
                    new Row(4, EnemyType.SHAMBLER, 1, 2)),
            // Quiet, then swarms.
            List.of(new Row(32, null, 0, 0),
                    new Row(36, EnemyType.SKITTERLING, 3, 5),
                    new Row(12, EnemyType.SAPPER, 1, 1),
                    new Row(12, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(8, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(24, null, 0, 0),
                    new Row(28, EnemyType.SHAMBLER, 2, 4),
                    new Row(20, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(14, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(14, EnemyType.SAPPER, 1, 2)),
            // Casters and what serves them; no raiders this deep.
            List.of(new Row(20, null, 0, 0),
                    new Row(30, EnemyType.SKITTERLING, 3, 5),
                    new Row(28, EnemyType.CINDER_ADEPT, 1, 1),
                    new Row(22, EnemyType.SHAMBLER, 2, 4)));

    private static final List<List<Row>> BIG = List.of(
            List.of(new Row(65, EnemyType.SCATTERGUNNER, 1, 2),
                    new Row(35, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(45, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(55, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(12, null, 0, 0),
                    new Row(55, EnemyType.SCATTERGUNNER, 2, 3),
                    new Row(33, EnemyType.CINDER_ADEPT, 1, 1)),
            List.of(new Row(4, null, 0, 0),
                    new Row(58, EnemyType.SCATTERGUNNER, 3, 5),
                    new Row(38, EnemyType.SAPPER, 2, 3)),
            List.of(new Row(40, null, 0, 0),
                    new Row(35, EnemyType.CINDER_ADEPT, 1, 2),
                    new Row(25, EnemyType.SCATTERGUNNER, 2, 4)),
            List.of(new Row(30, null, 0, 0),
                    new Row(35, EnemyType.CINDER_ADEPT, 1, 2),
                    new Row(35, EnemyType.SCATTERGUNNER, 3, 5)),
            List.of(new Row(16, null, 0, 0),
                    new Row(60, EnemyType.CINDER_ADEPT, 2, 3),
                    new Row(24, EnemyType.SHAMBLER, 3, 5)));

    private EnemyTable() {
    }

    /** What waits there, or null for nothing. */
    public static Group at(int layer, Spot spot) {
        if (spot.kind() == Spot.Kind.STAFF || spot.kind() == Spot.Kind.HEART) {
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
