package dev.arcana.staves.engine;

/** What some spells do besides changing numbers or firing something. {@link RowSpells} carries it out. */
public enum RowEffect {
    /** The spells up to the next ELSE or END_IF only count while many foes are near. */
    IF_FOES,
    /** ... while many projectiles are in the air nearby. */
    IF_PROJECTILES,
    /** ... while the caster is badly hurt. */
    IF_WOUNDED,
    /** ... every other time it is played. */
    IF_OTHER_TIME,
    ELSE,
    END_IF,
    /** Casts the first spell already used in this pass. */
    COPY_FIRST,
    /** Casts the last spell of the row. */
    COPY_LAST,
    /** Casts the two spells after it, which stay in the row. */
    COPY_NEXT_TWO,
    COPY_ALL,
    COPY_MODIFIERS,
    COPY_PROJECTILES,
    /** ... of the spells that stay where they are cast. */
    COPY_STANDING,
    /** Casts a random spell from another staff the caster carries. */
    COPY_BORROWED,
    /** Casts everything already played in this shot again. */
    COPY_SHOT,
    SPLIT_2(2, 5),
    SPLIT_3(3, 4),
    SPLIT_4(4, 4),
    SPLIT_10(10, 3),
    /** Puts every spell back in the row. */
    REFRESH,
    /** Casts any spell there is. */
    RANDOM_SPELL,
    RANDOM_PROJECTILE,
    RANDOM_STANDING,
    RANDOM_MODIFIER,
    /** Casts a random spell of the staff's row, taking one of its uses. */
    COPY_RANDOM,
    COPY_RANDOM_THREE_TIMES,
    COPY_THREE_RANDOM,
    /** Fires more of the next projectile along with it, each for its mana, in the spell's formation. */
    MORE_OF_NEXT,
    RANDOM_DAMAGE,
    /** Turns most of the staff's mana into damage. */
    MANA_TO_DAMAGE,
    /** Turns part of the caster's health into damage. */
    HEALTH_TO_DAMAGE,
    /** Turns part of the caster's gold into damage. */
    GOLD_TO_DAMAGE,
    /** Pays with the caster's health for the mana it gives. */
    HEALTH_TO_MANA,
    /** The staff recharges in 1.5 seconds, whatever it needs otherwise. What is played later still counts. */
    STEADY;

    /** How often a split casts its spell; 0 for everything else. */
    final int times;
    /** From this depth of splits inside splits on, a split casts its spell only once. */
    final int onceFrom;

    RowEffect() {
        this(0, 0);
    }

    RowEffect(int times, int onceFrom) {
        this.times = times;
        this.onceFrom = onceFrom;
    }

    boolean isIf() {
        return ordinal() <= IF_OTHER_TIME.ordinal();
    }

    /** Whether it can only be copied by another copying spell a few levels deep. Splits are bounded by the row. */
    boolean copies() {
        return switch (this) {
            case COPY_FIRST, COPY_LAST, COPY_NEXT_TWO, COPY_ALL, COPY_MODIFIERS, COPY_PROJECTILES, COPY_STANDING,
                 COPY_BORROWED, COPY_SHOT, REFRESH, RANDOM_SPELL, RANDOM_PROJECTILE, RANDOM_STANDING, RANDOM_MODIFIER,
                 COPY_RANDOM, COPY_RANDOM_THREE_TIMES, COPY_THREE_RANDOM -> true;
            default -> false;
        };
    }

    /** Whether it draws a spell once it is done, like a modifier. */
    boolean drawsOne() {
        return switch (this) {
            case IF_FOES, IF_PROJECTILES, IF_WOUNDED, IF_OTHER_TIME, ELSE, END_IF, COPY_SHOT, COPY_MODIFIERS,
                 COPY_STANDING, COPY_BORROWED, MORE_OF_NEXT, RANDOM_DAMAGE, MANA_TO_DAMAGE, HEALTH_TO_DAMAGE, GOLD_TO_DAMAGE,
                 HEALTH_TO_MANA, STEADY -> true;
            default -> false;
        };
    }
}
