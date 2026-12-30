package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The colour of a staff's crystal, from the spells in its row: a gradient along the crystal, blended from the row's
 * main spell types and weighted by how many spells of each there are. (Our own idea, not from Noita; the user chose
 * to keep it for its looks.)
 *
 * <p>The rule:
 * <ul>
 *   <li>Every spell that shows an element counts once for its {@link Type}: projectiles by how their bolt looks
 *       ({@link BoltParams#particle}), and the few modifiers that add an element (fire trail, explosive).</li>
 *   <li>Other modifiers, multicasts, empty slots and unknown spells don't count: they have no colour of their own.</li>
 *   <li>The {@link #MAIN_TYPES} most common types take part (ties: the one that comes first in the row). The rest are
 *       left out, so a mixed row stays readable instead of turning grey.</li>
 *   <li>The most common type sits at the bottom of the crystal, the next above it, each with a share of the height
 *       equal to its share of those spells, melting into its neighbours.</li>
 *   <li>Every type runs from a deeper shade at the bottom to a lighter one at the top, so a crystal of one type
 *       still looks like lit glass.</li>
 *   <li>A row with nothing to show has no gradient ({@link #ramp} is null): the staff keeps its tier's colour.</li>
 * </ul>
 *
 * <p>Metal parts that follow the crystal (the celestial staff's second ring) use {@link #metalRamp}: the same rule, with
 * calmer shades of each type that sit with the staff's gold and silver.
 *
 * <p>Pure and stateless. The caller keeps the result and asks again only when the row changes
 * (client/mesh/CrystalRamps).
 */
public final class CrystalColour {

    /**
     * What a spell counts as, with its shades at the bottom and at the top of the crystal, then the same two for metal
     * (0xRRGGBB, our own). The metal shades keep the type's hue, at about the lightness of the gold and silver rings and
     * a strength between theirs. Fire and earth keep more of the difference between their two ends, or they look like
     * one colour; spark and arcane a little more.
     */
    public enum Type {
        /** Electric sparks: bright electric blue. */
        SPARK(0x1450E0, 0x96DCFF, 0x96AEEE, 0x92DCFC),
        /** Flames, bombs and explosions. */
        FIRE(0xC82A08, 0xFFB45A, 0xF27855, 0xFFD09C),
        /** Frost: glacier turquoise. */
        ICE(0x28A0B4, 0xD2FFF8, 0x6DCFE3, 0xB7E3DD),
        /** Arcane magic: magenta-violet. */
        ARCANE(0x8A1EB4, 0xF0A0FF, 0xC698D5, 0xEFC3F6),
        /** Teleporting: deep indigo. */
        VOID(0x3416A0, 0x9C84FF, 0xB49FD3, 0xCABAF1),
        /** Digging and cutting: warm brown earth. */
        EARTH(0x6E3C14, 0xDCA864, 0xCA8756, 0xFCDAB4),
        /** Bouncing: acid green. */
        BOUNCE(0x4E8C10, 0xD8FF6E, 0xABC48F, 0xD2DFA6),
        /** Any other projectile: pearl-white light. */
        LIGHT(0x9CA0CC, 0xFFFFFF, 0xBFC3F0, 0xDDDDDD);

        private final int deep;
        private final int light;
        private final int metalDeep;
        private final int metalLight;

        Type(int deep, int light, int metalDeep, int metalLight) {
            this.deep = deep;
            this.light = light;
            this.metalDeep = metalDeep;
            this.metalLight = metalLight;
        }

        /** This type's own colour at {@code t} (0 = bottom of the crystal, 1 = top). */
        public int at(double t) {
            return mix(deep, light, t);
        }

        /** This type's own colour on metal at {@code t} (0 = bottom, 1 = top). */
        public int metalAt(double t) {
            return mix(metalDeep, metalLight, t);
        }

        private int shade(double t, boolean metal) {
            return metal ? metalAt(t) : at(t);
        }
    }

    /** One type's share of the crystal (all shares add up to 1). */
    public record Share(Type type, double weight) {
    }

    /** At most this many types show at once. */
    public static final int MAIN_TYPES = 3;

    /** Colours in a {@link #ramp}, from the bottom of the crystal (index 0) to its top. */
    public static final int RAMP = 33;

    private CrystalColour() {
    }

    /** The type a spell counts as, or null if it has no colour of its own. */
    public static Type typeOf(SpellDef spell) {
        if (spell.bolt() != null) {
            return switch (spell.bolt().particle()) {
                case "spark", "crackle", "storm", "leap", "cloud" -> Type.SPARK;
                case "flame", "bomb", "stick", "comet", "star", "grave", "crate", "elk", "lava", "blood", "dark" -> Type.FIRE;
                case "frost", "bubble", "crystal", "rime", "fish", "water" -> Type.ICE;
                case "arcane", "glimmer", "sleeper", "hex", "whirl", "bitter", "passing", "ooze" -> Type.ARCANE;
                case "teleport", "void" -> Type.VOID;
                case "dig", "saw", "quarrel", "disc", "grapple", "earth", "oil", "rock", "spirits", "fly", "wasp", "egg" -> Type.EARTH;
                case "bounce", "skip", "seed", "mend", "barrier", "acid", "sludge", "shield" -> Type.BOUNCE;
                default -> Type.LIGHT;
            };
        }
        return switch (spell.id()) {
            case "fire_trail", "explosive_projectile" -> Type.FIRE;
            default -> null;
        };
    }

    /** The row's main types, most common first; empty when nothing in the row has a colour. */
    public static List<Share> shares(List<SpellDef> deck) {
        Map<Type, Integer> counts = new LinkedHashMap<>(); // keeps the order types first appear in
        for (SpellDef spell : deck) {
            Type type = typeOf(spell);
            if (type != null) {
                counts.merge(type, 1, Integer::sum);
            }
        }
        List<Map.Entry<Type, Integer>> main = new ArrayList<>(counts.entrySet());
        main.sort((a, b) -> b.getValue() - a.getValue()); // stable: ties stay in row order
        main = main.subList(0, Math.min(MAIN_TYPES, main.size()));
        double total = main.stream().mapToInt(Map.Entry::getValue).sum();
        return main.stream().map(e -> new Share(e.getKey(), e.getValue() / total)).toList();
    }

    /** The crystal's colours from bottom to top ({@link #RAMP} of 0xRRGGBB), or null to keep the tier's own. */
    public static int[] ramp(List<SpellDef> deck) {
        return ramp(deck, false);
    }

    /** The same gradient in the types' metal shades, or null (exactly when {@link #ramp} is) to keep the metal's own. */
    public static int[] metalRamp(List<SpellDef> deck) {
        return ramp(deck, true);
    }

    private static int[] ramp(List<SpellDef> deck, boolean metal) {
        List<Share> shares = shares(deck);
        if (shares.isEmpty()) {
            return null;
        }
        int[] out = new int[RAMP];
        for (int i = 0; i < RAMP; i++) {
            out[i] = colourAt(shares, i / (double) (RAMP - 1), metal);
        }
        return out;
    }

    /**
     * Each type fills its share of the height. Two neighbours melt into each other around the line between them, over
     * half of the smaller one's share to either side, so even a small share shows its pure colour somewhere.
     */
    private static int colourAt(List<Share> shares, double t, boolean metal) {
        double line = 0; // where the current type's share ends
        for (int i = 0; i < shares.size() - 1; i++) {
            Share here = shares.get(i);
            Share next = shares.get(i + 1);
            line += here.weight();
            double fade = Math.min(here.weight(), next.weight()) / 2;
            if (t < line + fade) {
                return mix(here.type().shade(t, metal), next.type().shade(t, metal),
                        (t - (line - fade)) / (2 * fade));
            }
        }
        return shares.get(shares.size() - 1).type().shade(t, metal);
    }

    /** Blends as light does (roughly linear light), so two bright colours don't meet in a muddy, dark middle. */
    static int mix(int a, int b, double k) {
        double w = Math.max(0, Math.min(1, k));
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double x = a >> shift & 0xFF;
            double y = b >> shift & 0xFF;
            out |= (int) Math.round(Math.sqrt(x * x * (1 - w) + y * y * w)) << shift;
        }
        return out;
    }
}
