package dev.arcana.perks.engine;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;

import java.util.Set;

/** Pocket Bombs: which loose spells can be thrown by hand, and what a throw costs. */
public final class PocketBombs {

    /** The spells that are a thing to throw rather than a bolt: ours of the ones Noita marks this way. */
    private static final Set<SpellDef> BOMBS = Set.of(Spells.BOMB, Spells.BLAST_STICK, Spells.GLIMMER_CHARGE,
            Spells.HALLOWED_BOMB, Spells.FIRE_KEG);
    /** Never quicker than this from one throw to the next. */
    private static final int LEAST_WAIT = 8;

    private PocketBombs() {
    }

    public static boolean isBomb(SpellDef spell) {
        return spell != null && BOMBS.contains(spell);
    }

    /** Ticks until the next throw. */
    public static int wait(SpellDef spell) {
        return Math.max(LEAST_WAIT, spell.castDelayDelta());
    }

    /** Uses left after a throw. With {@code endless}, only spells that always stay limited lose one. */
    public static int usesAfter(SpellDef spell, int uses, boolean endless) {
        return !spell.limited() || endless && !spell.staysLimited() ? uses : Math.max(0, uses - 1);
    }
}
