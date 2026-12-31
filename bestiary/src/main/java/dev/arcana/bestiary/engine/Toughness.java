package dev.arcana.bestiary.engine;

/**
 * How many times their normal health the enemies of a world have: 1 to 3, in quarters, and the bosses by a setting of their own
 * ({@link Whose}). The host sets both; how many play never changes them. Nobody's health is really raised: each point of damage counts for that much less. So everyone keeps their
 * share of health when it changes, nothing else that looks at health notices, and Minecraft's limit of 1024 doesn't matter.
 */
public final class Toughness {

    /** The two settings. Neither touches the other. */
    public enum Whose {
        /** Everyone but the bosses: the boss's helpers and the guardians of the rest rooms too, as in Noita. */
        ENEMIES("Enemy health", "Enemies"),
        BOSSES("Boss health", "Bosses");

        private final String title;
        private final String who;

        Whose(String title, String who) {
            this.title = title;
            this.who = who;
        }

        public String title() {
            return title;
        }

        public String who() {
            return who;
        }

        public static Whose of(EnemyType kind) {
            return kind.boss() ? BOSSES : ENEMIES;
        }
    }

    /** In quarters, as it is kept and sent. */
    public static final int NORMAL = 4;
    public static final int MOST = 12;

    private Toughness() {
    }

    public static int clamp(int quarters) {
        return Math.clamp(quarters, NORMAL, MOST);
    }

    public static double times(int quarters) {
        return clamp(quarters) / 4.0;
    }

    /** The quarters of a number such as 1.75, or -1 if it isn't one of the steps. */
    public static int quarters(double times) {
        double quarters = times * 4.0;
        return quarters == Math.rint(quarters) && quarters >= NORMAL && quarters <= MOST ? (int) quarters : -1;
    }

    /** Such as "1x" or "1.75x". */
    public static String label(int quarters) {
        int q = clamp(quarters);
        return q / 4 + new String[] {"", ".25", ".5", ".75"}[q % 4] + "x";
    }

    /**
     * What each point of damage or healing is divided by.
     *
     * @param full    the health it should have, before the setting
     * @param holds   the health Minecraft lets it have
     * @param setting what the host has set, or 1 for whoever is on the players' side
     */
    public static double divisor(double full, double holds, double setting) {
        return Math.max(1.0, full / holds) * setting;
    }
}
