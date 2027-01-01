package dev.arcana.materials.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * What someone has drunk. As in Noita a stomach holds about seven and a half flasks and empties by itself after a
 * while; drinking on when it is full hurts; and what was drunk does to the body what it is known for, longer the more
 * of it there was. How strong each effect is, is ours.
 */
public final class Stomach {
    /** In eighths of a block, like flasks. */
    public static final int CAPACITY = Flask.CAPACITY * 15 / 2;
    /** Seconds until it begins to empty, and per eighth of a block then. */
    private static final double KEEPS = 10.0;
    private static final double EMPTIES = 1.0;
    /** Points of damage for each eighth of a block too much. */
    public static final double TOO_MUCH_HURTS = 0.6;
    /** No effect lasts longer than this many seconds, however much was drunk. */
    public static final double LONGEST = 60.0;

    public enum Effect {
        /** Venom or something as bad: {@link Contact#VENOM} points a second. */
        POISONED,
        /** It wants out again. */
        SICK,
        DRUNK,
        /** On fire from the inside. */
        BURNING,
        // The rest is what a stain of the same liquid does.
        BLINKING(Power.BLINK), RAGING(Power.RAGE), CHARMED(Power.CHARM), MUDDLED(Power.MUDDLE), HASTY(Power.HASTE),
        LIFTED(Power.LIFT), CHARGING(Power.MANA), MENDING(Power.MEND), WANING(Power.WEAK),
        /** Cold from the inside: slow, and it hurts. New ones go at the end: they are saved by their place. */
        FREEZING;

        private final Power power;

        Effect() {
            this(null);
        }

        Effect(Power power) {
            this.power = power;
        }

        /** The power it gives, or null. */
        public Power power() {
            return power;
        }
    }

    /** All powers what was drunk gives now, as {@link Power#bit}s. */
    public int powers() {
        int powers = 0;
        for (Effect e : Effect.values()) {
            if (e.power != null && left(e) > 0) {
                powers |= e.power.bit();
            }
        }
        return powers;
    }

    private double full;
    private double keeps;
    private final double[] seconds = new double[Effect.values().length];

    /** Seconds of an effect for each eighth of a block of a material. */
    public static double perEighth(Material m, Effect e) {
        return switch (e) {
            case POISONED -> switch (m) {
                case ACID -> 2.0;
                case VENOM -> 1.2;
                case SLUDGE -> 0.9;
                case OIL -> 0.4;
                default -> 0.0;
            };
            // Protection and invisibility only work on the skin.
            case SICK -> m == Material.OIL || m == Material.SLIME || m == Material.WARD || m == Material.VEIL ? 1.5 : 0.0;
            case DRUNK -> m == Material.SPIRITS ? 3.0 : 0.0;
            case BURNING -> m == Material.LAVA ? 0.8 : 0.0;
            case BLINKING -> m == Material.BLINK ? 0.4 : 0.0;
            case RAGING -> m == Material.RAGE ? 1.0 : 0.0;
            case CHARMED -> m == Material.CHARM ? 1.3 : 0.0;
            case MUDDLED -> m == Material.MUDDLE ? 0.7 : 0.0;
            case HASTY -> m == Material.HASTE ? 1.3 : m == Material.GALE ? 0.7 : 0.0;
            case LIFTED -> m == Material.LIFT ? 1.3 : m == Material.GALE ? 0.7 : 0.0;
            case CHARGING -> m == Material.MANA ? 1.3 : 0.0;
            case MENDING -> m == Material.MEND ? 0.5 : 0.0;
            case WANING -> m == Material.WEAK ? 1.3 : 0.0;
            case FREEZING -> m == Material.RIME ? 1.5 : 0.0;
        };
    }

    /** @return how many eighths were too much */
    public double swallow(Material m, int eighths) {
        return swallow(m, eighths, true);
    }

    /** @param fills false for something that has its effects but leaves the stomach as full as it was */
    public double swallow(Material m, int eighths, boolean fills) {
        double before = full;
        if (fills) {
            full += eighths;
            keeps = KEEPS;
        }
        for (Effect e : Effect.values()) {
            seconds[e.ordinal()] = Math.min(LONGEST, seconds[e.ordinal()] + eighths * perEighth(m, e));
        }
        double over = Math.max(0.0, full - Math.max(CAPACITY, before));
        full = Math.min(full, CAPACITY);
        return over;
    }

    /** Ends one effect. */
    public void cure(Effect e) {
        seconds[e.ordinal()] = 0.0;
    }

    /** At least this full, from 0 to 1. */
    public void fillTo(double share) {
        full = Math.max(full, CAPACITY * share);
        keeps = KEEPS;
    }

    public void pass(double time) {
        pass(time, 1.0);
    }

    /** @param hunger how many times faster it empties than usual */
    public void pass(double time, double hunger) {
        for (int i = 0; i < seconds.length; i++) {
            seconds[i] = Math.max(0.0, seconds[i] - time);
        }
        double hungry = Math.max(0.0, time * hunger - keeps);
        keeps = Math.max(0.0, keeps - time * hunger);
        full = Math.max(0.0, full - hungry / EMPTIES);
    }

    /** 0 to 1. */
    public double fullness() {
        return full / CAPACITY;
    }

    public double left(Effect e) {
        return seconds[e.ordinal()];
    }

    public boolean isEmpty() {
        for (double s : seconds) {
            if (s > 0) {
                return false;
            }
        }
        return full <= 0;
    }

    /** For saving. */
    public List<Double> save() {
        List<Double> out = new ArrayList<>(List.of(full, keeps));
        for (double s : seconds) {
            out.add(s);
        }
        return out;
    }

    public static Stomach load(List<Double> saved) {
        Stomach s = new Stomach();
        if (saved.size() >= 2) { // one from before there were more effects is shorter
            s.full = saved.get(0);
            s.keeps = saved.get(1);
            for (int i = 0; i < Math.min(s.seconds.length, saved.size() - 2); i++) {
                s.seconds[i] = saved.get(i + 2);
            }
        }
        return s;
    }
}
