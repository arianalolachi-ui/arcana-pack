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
    ENVENOMED("envenomed", Material.VENOM, true);

    private final String id;
    private final Material from;
    private final boolean stopsFire;

    Stain(String id, Material from, boolean stopsFire) {
        this.id = id;
        this.from = from;
        this.stopsFire = stopsFire;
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

    /** The stain a material leaves, or null. */
    public static Stain of(Material m) {
        return BY_MATERIAL[m.id()];
    }
}
