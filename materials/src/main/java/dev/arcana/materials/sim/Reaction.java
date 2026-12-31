package dev.arcana.materials.sim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * What happens when two materials touch. The first one is the active side: it looks at its six neighbours at each of
 * its own updates (so it has to be a liquid), and {@code chance} (in 1024) is rolled for every neighbour that matches. A pair needs only one entry.
 *
 * <p>The structure is Noita's (a list of pairs, each with a chance and what both become). The chances are ours: a cell
 * here is a whole block and not a pixel, so everything is much rarer per update to take a similar time to look at.
 *
 * <p>Fire is not in here: flames and molten rock light whatever has a {@link Material#flammability()}.
 */
public record Reaction(Material active, Material other, int chance, Material activeTo, Material otherTo) {
    private static final int CERTAIN = 1024;
    private static final int ACID_EATS = 26;

    private static final Reaction[] ALL = Stream.of(plain(), magic(), cold(), building()).flatMap(Arrays::stream)
            .toArray(Reaction[]::new);

    private static Reaction[] plain() {
        return new Reaction[]{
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
            eats(Material.COPPER),
            // About one block of acid lost to the air for every five it eats.
            new Reaction(Material.ACID, Material.AIR, ACID_EATS / 5, Material.FUMES, Material.AIR),
            new Reaction(Material.ACID, Material.FUMES, ACID_EATS / 4, Material.FUMES, Material.AIR),

            new Reaction(Material.SLUDGE, Material.WATER, 20, Material.WATER, Material.WATER),
            new Reaction(Material.SPIRITS, Material.SLIME, 40, Material.SPIRITS, Material.SMOKE),
            new Reaction(Material.VENOM, Material.BLOOD, 20, Material.SMOKE, Material.SLIME),
            new Reaction(Material.SLIME, Material.WATER, 30, Material.AIR, Material.WATER),
        };
    }

    /** What magic liquids do to each other and to the rest: the pairs of Noita's list that we have both sides of. */
    private static Reaction[] magic() {
        List<Reaction> all = new ArrayList<>(List.of(
            new Reaction(Material.MUDDLE, Material.RAGE, 25, Material.CHARM, Material.CHARM),
            new Reaction(Material.HASTE, Material.LIFT, 15, Material.GALE, Material.GALE),
            new Reaction(Material.MUDDLE, Material.COPPER, 45, Material.LIFT, Material.LIFT),
            new Reaction(Material.MANA, Material.WATER, 12, Material.MANA, Material.MANA),
            new Reaction(Material.MANA, Material.COPPER, 25, Material.MANA, Material.STEAM),
            new Reaction(Material.VEIL, Material.WATER, 21, Material.WATER, Material.WATER),
            new Reaction(Material.BLINK, Material.MANA, 10, Material.FLAME, Material.MANA),
            new Reaction(Material.BLINK, Material.MUDDLE, 100, Material.FLAME, Material.FLAME),
            // Weakness spoils what it touches, and feeds on the fumes of acid.
            new Reaction(Material.WEAK, Material.RAGE, 60, Material.WEAK, Material.WATER),
            new Reaction(Material.WEAK, Material.LIFT, 60, Material.SLUDGE, Material.SLUDGE),
            new Reaction(Material.WEAK, Material.MANA, 60, Material.STEAM, Material.STEAM),
            new Reaction(Material.WEAK, Material.WARD, 80, Material.SMOKE, Material.ACID),
            new Reaction(Material.WEAK, Material.FUMES, 60, Material.WEAK, Material.WEAK),
            // Clean things stay as they are, except that the powder goes bad on what heals.
            new Reaction(Material.MEND, Material.PURE, 80, Material.GUNPOWDER, Material.GUNPOWDER),
            new Reaction(Material.LAVA, Material.PURE, CERTAIN, Material.GUNPOWDER, Material.GUNPOWDER),
            // Molten rock boils these away; the others cool it, as water does.
            new Reaction(Material.LAVA, Material.BLINK, 700, Material.LAVA, Material.STEAM),
            new Reaction(Material.LAVA, Material.WEAK, 700, Material.LAVA, Material.STEAM),
            new Reaction(Material.LAVA, Material.MEND, 700, Material.LAVA, Material.STEAM)));
        for (Material m : List.of(Material.HASTE, Material.LIFT, Material.GALE, Material.WEAK)) {
            all.add(new Reaction(m, Material.SLIME, 50, Material.STEAM, Material.FLAME));
        }
        for (Material m : Material.values()) {
            if (m.isMagic() && m != Material.BLINK && m != Material.WEAK && m != Material.MEND) {
                all.add(new Reaction(Material.LAVA, m, CERTAIN, Material.ROCK, Material.STEAM));
            }
            if (isImpure(m)) {
                all.add(new Reaction(m, Material.PURE, 80, Material.WATER, Material.PURE));
            }
        }
        return all.toArray(Reaction[]::new);
    }

    /** Cement, glue and gold. Cement only sets where it lies still ({@link MaterialSim}). */
    private static Reaction[] building() {
        return new Reaction[]{
            // Some fifteen seconds for a flat face, a few for a heap; then the rest follows from there.
            new Reaction(Material.CEMENT, Material.AIR, 14, Material.CONCRETE, Material.AIR),
            new Reaction(Material.CEMENT, Material.CONCRETE, 40, Material.CONCRETE, Material.CONCRETE),
            new Reaction(Material.CEMENT, Material.WATER, 10, Material.CONCRETE, Material.AIR),
            new Reaction(Material.CEMENT, Material.FLAME, 300, Material.CONCRETE, Material.AIR),
            new Reaction(Material.LAVA, Material.CEMENT, CERTAIN, Material.ROCK, Material.ROCK),
            new Reaction(Material.MANA, Material.GOLD, 25, Material.MANA, Material.STEAM),
            eats(Material.CEMENT), eats(Material.CONCRETE), eats(Material.GOLD),
        };
    }

    /** Ice, and the liquid that makes it. Flames melt ice too: that is the flame's business ({@link MaterialSim}). */
    private static Reaction[] cold() {
        List<Reaction> all = new ArrayList<>(List.of(
            new Reaction(Material.RIME, Material.WATER, 900, Material.RIME, Material.ICE),
            // A film of it lasts some seconds in the open, a pool a minute or so.
            new Reaction(Material.RIME, Material.AIR, 10, Material.COLD_VAPOUR, Material.AIR),
            new Reaction(Material.LAVA, Material.RIME, CERTAIN, Material.ROCK, Material.COLD_VAPOUR),
            eats(Material.ICE)));
        for (Material m : Material.values()) {
            if (m.isIce()) {
                // It melts, and what comes of it cools the rock in its own way.
                all.add(new Reaction(Material.LAVA, m, 400, Material.LAVA, m.thawed()));
            }
        }
        return all.toArray(Reaction[]::new);
    }

    /** Whether the cleansing powder makes water of it. */
    static boolean isImpure(Material m) {
        return m.isMagic() && m != Material.MEND || m == Material.OIL || m == Material.SPIRITS || m == Material.BLOOD
                || m == Material.SLUDGE || m == Material.VENOM || m == Material.ACID || m == Material.RIME
                || m == Material.GLUE || m == Material.CEMENT;
    }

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
