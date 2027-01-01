package dev.arcana.materials.compat;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** What the materials do with the bestiary's enemies. Only loaded when that mod is there. */
public final class BestiaryHooks {

    private BestiaryHooks() {
    }

    /** Lightning is in its body: it charges the water and the metal it touches, and electricity does nothing to it. */
    public static boolean isCharged(LivingEntity creature) {
        return creature instanceof ArcanaEnemy enemy && enemy.kind() == EnemyType.STORM_ADEPT;
    }

    /** Mages neither rise nor sink in a liquid. */
    public static boolean isMage(LivingEntity creature) {
        return creature instanceof ArcanaEnemy enemy && enemy.kind().herd() == Herd.CASTERS;
    }

    /** Puts gold in a player's purse. */
    public static void gold(ServerPlayer player, int amount) {
        Gold.add(player, amount);
    }

    /** An enemy fights on the players' side for this many ticks from now. */
    public static void charm(LivingEntity creature, int ticks) {
        if (creature instanceof ArcanaEnemy enemy) {
            enemy.charm(ticks);
        }
    }
}
