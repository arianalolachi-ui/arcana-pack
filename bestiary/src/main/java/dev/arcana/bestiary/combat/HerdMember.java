package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.Herd;

/** An entity that belongs to a herd: its own herd's shots pass it. */
public interface HerdMember {
    Herd herd();
}
