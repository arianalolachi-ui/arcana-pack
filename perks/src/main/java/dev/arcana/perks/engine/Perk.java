package dev.arcana.perks.engine;

/**
 * One perk: what it is called and how it may be offered and stacked. What it does lives where it is used:
 * {@link PerkShots} for a staff's shots, {@link PerkRun} for the altar rules, and the Minecraft side for the rest.
 *
 * @param id          saved in worlds, so never change it
 * @param description one or two short sentences for the player
 * @param max         how many copies one player can have (1 = doesn't stack)
 * @param listCopies  at most this many copies go into a run's offer list
 * @param worldwide   changes the run rather than the player, so in co-op it works for both and its copies are counted
 *                    over all players together
 * @param oneOff      does its work the moment it is taken; there is nothing to give back later
 */
public record Perk(String id, String name, String description, int max, int listCopies, boolean worldwide,
                   boolean oneOff) {

    /** Stands for "no limit". */
    public static final int NO_MAX = Integer.MAX_VALUE;

    public boolean stacks() {
        return max > 1;
    }

    static Perk single(String id, String name, String description) {
        return new Perk(id, name, description, 1, 1, false, false);
    }

    /** Can be taken again and again; up to two copies in the offer list. */
    static Perk stacking(String id, String name, String description) {
        return new Perk(id, name, description, NO_MAX, 2, false, false);
    }

    /** Stacks, but the offer list never holds more than one copy. */
    static Perk rare(String id, String name, String description) {
        return new Perk(id, name, description, NO_MAX, 1, false, false);
    }

    Perk upTo(int copies) {
        return new Perk(id, name, description, copies, listCopies, worldwide, oneOff);
    }

    Perk listed(int copies) {
        return new Perk(id, name, description, max, copies, worldwide, oneOff);
    }

    Perk forEveryone() {
        return new Perk(id, name, description, max, listCopies, true, oneOff);
    }

    Perk once() {
        return new Perk(id, name, description, max, listCopies, worldwide, true);
    }
}
