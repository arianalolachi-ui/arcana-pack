package dev.arcana.materials.sim;

import java.util.Arrays;

/**
 * What happens when two materials touch. The first one is the active side: it looks at its six neighbours at each of
 * its own updates, and {@code chance} (in 1024) is rolled for every neighbour that matches. A pair needs only one entry.
 *
 * <p>The structure is Noita's (a list of pairs, each with a chance and what both become). The chances are ours: a cell
 * here is a whole block and not a pixel, so everything is much rarer per update to take a similar time to look at.
 *
 * <p>Fire is not in here: flames and molten rock light whatever has a {@link Material#flammability()}.
 */
public record Reaction(Material active, Material other, int chance, Material activeTo, Material otherTo) {
    private static final int CERTAIN = 1024;
    private static final int ACID_EATS = 26;

    private static final Reaction[] ALL = {
            new Reaction(Material.LAVA, Material.WATER, CERTAIN, Material.ROCK, Material.STEAM),
            new Reaction(Material.LAVA, Material.BLOOD, CERTAIN, Material.ROCK, Material.STEAM),
            new Reaction(Material.LAVA, Material.SLUDGE, CERTAIN, Material.TAINTED_ROCK, Material.TOXIC_GAS),
            new Reaction(Material.LAVA, Material.SLIME, CERTAIN, Material.ROCK, Material.ROCK),
            new Reaction(Material.LAVA, Material.VENOM, CERTAIN, Material.TAINTED_ROCK, Material.TOXIC_GAS),
            new Reaction(Material.LAVA, Material.SNOW, 400, Material.LAVA, Material.WATER),
            // Sand melts, and the heat that took is gone: the pool moves on, it doesn't grow.
            new Reaction(Material.LAVA, Material.SAND, 200, Material.SMOKE, Material.LAVA),

            eats(Material.EARTH), eats(Material.ROCK), eats(Material.TAINTED_ROCK), eats(Material.SAND),
            eats(Material.LOOSE_EARTH), eats(Material.RUBBLE),
            eats(Material.GUNPOWDER), eats(Material.WATER), eats(Material.BLOOD), eats(Material.SLUDGE),
            eats(Material.SLIME), eats(Material.VENOM), eats(Material.COAL), eats(Material.SNOW),
            // About one block of acid lost to the air for every five it eats.
            new Reaction(Material.ACID, Material.AIR, ACID_EATS / 5, Material.FUMES, Material.AIR),
            new Reaction(Material.ACID, Material.FUMES, ACID_EATS / 4, Material.FUMES, Material.AIR),

            new Reaction(Material.SLUDGE, Material.WATER, 20, Material.WATER, Material.WATER),
            new Reaction(Material.SPIRITS, Material.SLIME, 40, Material.SPIRITS, Material.SMOKE),
            new Reaction(Material.VENOM, Material.BLOOD, 20, Material.SMOKE, Material.SLIME),
            new Reaction(Material.SLIME, Material.WATER, 30, Material.AIR, Material.WATER),
    };

    private static Reaction eats(Material food) {
        return new Reaction(Material.ACID, food, ACID_EATS, Material.ACID, Material.FUMES);
    }

    /** By {@code active << 8 | other}: the pair's index in {@link #ALL}, or -1. */
    private static final byte[] TABLE = new byte[Material.values().length << 8];
    private static final boolean[] ACTIVE = new boolean[Material.values().length];

    static {
        Arrays.fill(TABLE, (byte) -1);
        for (int n = 0; n < ALL.length; n++) {
            TABLE[ALL[n].active.id() << 8 | ALL[n].other.id()] = (byte) n;
            ACTIVE[ALL[n].active.id()] = true;
        }
    }

    /** The reaction of {@code active} with a neighbour, or null. */
    static Reaction of(int active, int other) {
        int n = TABLE[active << 8 | other];
        return n < 0 ? null : ALL[n];
    }

    /** True if this material is the active side of anything. */
    static boolean isActive(byte id) {
        return ACTIVE[id];
    }
}
