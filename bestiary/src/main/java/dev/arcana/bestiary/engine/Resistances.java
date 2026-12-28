package dev.arcana.bestiary.engine;

import java.util.EnumMap;
import java.util.Map;

/** How much of each kind of damage a creature really takes: 1 = all of it, 0 = immune. Immutable. */
public final class Resistances {

    /** What every creature starts from, players included: nothing in this pack is hurt by falling. */
    public static final Resistances BASE = new Resistances(Map.of(DamageType.FALL, 0.0));

    private final Map<DamageType, Double> factors;

    private Resistances(Map<DamageType, Double> factors) {
        this.factors = factors;
    }

    /** A copy with one factor changed. */
    public Resistances with(DamageType type, double factor) {
        if (!(factor >= 0.0)) {
            throw new IllegalArgumentException("factor must be 0 or more: " + factor);
        }
        Map<DamageType, Double> copy = new EnumMap<>(DamageType.class);
        copy.putAll(factors);
        copy.put(type, factor);
        return new Resistances(copy);
    }

    public double factor(DamageType type) {
        return factors.getOrDefault(type, 1.0);
    }
}
