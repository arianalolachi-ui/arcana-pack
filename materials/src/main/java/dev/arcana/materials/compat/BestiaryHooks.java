package dev.arcana.materials.compat;

import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.world.entity.LivingEntity;

/** What the materials do with the bestiary's enemies. Only loaded when that mod is there. */
public final class BestiaryHooks {

    private BestiaryHooks() {
    }

    /** An enemy fights on the players' side for this many ticks from now. */
    public static void charm(LivingEntity creature, int ticks) {
        if (creature instanceof ArcanaEnemy enemy) {
            enemy.charm(ticks);
        }
    }
}
