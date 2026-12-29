package dev.arcana.staves.engine;

/**
 * The staff tiers: a look, and the stats of a staff that has none of its own ({@link StaffStats}). Stats are
 * placeholders; recipes (rarer materials for higher tiers) come later.
 * Higher tiers get more slots, a bigger mana pool, faster regen, shorter delays and tighter spread.
 */
public enum StaffTier {
    APPRENTICE("apprentice", "Apprentice Staff", new StaffStats(3, 60, 12, 12, 40, 5.0)),
    ADEPT("adept", "Adept Staff", new StaffStats(4, 100, 20, 10, 30, 4.0)),
    MASTER("master", "Master Staff", new StaffStats(6, 160, 35, 8, 22, 3.0)),
    ARCHMAGE("archmage", "Archmage Staff", new StaffStats(8, 260, 60, 6, 16, 2.0)),
    CELESTIAL("celestial", "Celestial Staff", new StaffStats(12, 450, 110, 4, 10, 0.0));

    private final String id;
    private final String displayName;
    private final StaffStats stats;

    StaffTier(String id, String displayName, StaffStats stats) {
        this.id = id;
        this.displayName = displayName;
        this.stats = stats;
    }

    public String id() {
        return id;
    }

    /** Registry path of the item, e.g. "apprentice_staff". */
    public String itemId() {
        return id + "_staff";
    }

    public String displayName() {
        return displayName;
    }

    public StaffStats stats() {
        return stats;
    }
}
