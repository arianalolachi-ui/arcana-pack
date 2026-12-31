package dev.arcana.materials.sim;

/** What can cling to a creature that touches a liquid. The ids are used for icons, names and saving: keep the order. */
public enum Stain {
    SOAKED("soaked", Material.WATER, true),
    /** Slippery, and burns long and well. */
    OILY("oily", Material.OIL, false),
    /** Hits are a little more often critical. */
    BLOODIED("bloodied", Material.BLOOD, true),
    /** Slow on foot. */
    OOZY("oozy", Material.SLIME, true),
    /** Health drains away. */
    BLIGHTED("blighted", Material.SLUDGE, true),
    /** Sways. */
    TIPSY("tipsy", Material.SPIRITS, false),
    /** Health drains away faster. */
    ENVENOMED("envenomed", Material.VENOM, true),
    // Magic. Some run off much faster than others, and a charm only washes off.
    FLICKERING("flickering", Material.BLINK, Rate.QUICK, Power.BLINK),
    ENRAGED("enraged", Material.RAGE, 1.0, Power.RAGE),
    CHARMED("charmed", Material.CHARM, 0.0, Power.CHARM),
    VEILED("veiled", Material.VEIL, 1.0, Power.VEIL),
    MUDDLED("muddled", Material.MUDDLE, Rate.QUICK, Power.MUDDLE),
    QUICKENED("quickened", Material.HASTE, 1.0, Power.HASTE),
    FEATHERLIGHT("featherlight", Material.LIFT, 1.0, Power.LIFT),
    GALEBORNE("galeborne", Material.GALE, 0.5, Power.HASTE, Power.LIFT),
    WARDED("warded", Material.WARD, Rate.QUICK, Power.WARD),
    GLIMMERING("glimmering", Material.MANA, Rate.QUICK, Power.MANA),
    MENDING("mending", Material.MEND, Rate.QUICK, Power.MEND),
    WANING("waning", Material.WEAK, 1.0, Power.WEAK);

    private static final class Rate {
        static final double QUICK = 3.0;
    }

    private final double dries;
    private final int powers;
    private final String id;
    private final Material from;
    private final boolean stopsFire;

    Stain(String id, Material from, boolean stopsFire) {
        this.id = id;
        this.from = from;
        this.stopsFire = stopsFire;
        this.dries = 1.0;
        this.powers = 0;
    }

    Stain(String id, Material from, double dries, Power... powers) {
        this.id = id;
        this.from = from;
        this.stopsFire = false;
        this.dries = dries;
        int bits = 0;
        for (Power p : powers) {
            bits |= p.bit();
        }
        this.powers = bits;
    }

    /** How many times faster than most it drops off. */
    public double dries() {
        return dries;
    }

    /** The {@link Power}s it gives, as {@link Power#bit}s. */
    public int powers() {
        return powers;
    }

    /** Whether one would rather be rid of it. */
    public boolean isHarmful() {
        return switch (this) {
            case BLIGHTED, ENVENOMED, FLICKERING, ENRAGED, MUDDLED, WANING -> true;
            default -> false;
        };
    }

    public String id() {
        return id;
    }

    public Material from() {
        return from;
    }

    /** Whoever wears this can't burn, until the fire has dried it off. */
    public boolean stopsFire() {
        return stopsFire;
    }

    private static final Stain[] BY_MATERIAL = new Stain[Material.values().length];

    static {
        for (Stain s : values()) {
            BY_MATERIAL[s.from.id()] = s;
        }
    }

    /** The stain that gives this power and no other. */
    public static Stain of(Power power) {
        for (Stain s : values()) {
            if (s.powers == power.bit()) {
                return s;
            }
        }
        throw new IllegalArgumentException(power.name());
    }

    /** The stain a material leaves, or null. */
    public static Stain of(Material m) {
        return BY_MATERIAL[m.id()];
    }
}
