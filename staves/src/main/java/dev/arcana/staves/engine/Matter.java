package dev.arcana.staves.engine;

/**
 * What a bolt does with the materials mod's materials. That mod is optional: without it these do nothing.
 *
 * @param block  the material's block name there, such as "oil"; for {@link How#SUCK} "powder" or "liquid"
 * @param cells  blocks of it a turn (the part after the point is a chance), or in all for {@link How#SPLASH}
 * @param radius how far from the bolt, in blocks
 * @param every  ticks between two turns
 */
public record Matter(String block, How how, double cells, double radius, int every) {

    public enum How {
        /** Where the bolt ends, nearest places first. */
        SPLASH,
        /** Falls from it, from anywhere within its radius on a level. */
        DRIP,
        /** Appears anywhere within its radius. */
        MIST,
        /** Appears on a ball of its radius. */
        SHELL,
        /** Spreads level from its middle to its radius, over its life. */
        SEA,
        /** Where the bolt ends, everything within its radius that isn't air or too hard turns into it. */
        TURN,
        /** Takes powders or liquids within its radius away, and lets them all go where it ends. */
        SUCK
    }

    /** Whether it does something while the bolt lives, rather than where it ends. */
    public boolean works() {
        return how != How.SPLASH && how != How.TURN;
    }
}
