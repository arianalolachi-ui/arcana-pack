package dev.arcana.staves.engine;

/** What a spell of kind OTHER does to the staff's row. {@link RowSpells} carries it out. */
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
    /** Casts a random spell from another staff the caster carries. */
    COPY_BORROWED,
    /** Casts everything already played in this shot again. */
    COPY_SHOT,
    SPLIT_2(2, 5),
    SPLIT_3(3, 4),
    SPLIT_4(4, 4),
    SPLIT_10(10, 3),
    /** Puts every spell back in the row. */
    REFRESH;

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
        return this == REFRESH || ordinal() >= COPY_FIRST.ordinal() && times == 0;
    }
}
