package dev.arcana.bestiary.compat;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.staves.cast.BoltHit;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.cast.Purse;
import dev.arcana.staves.rules.Kick;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** What the bestiary and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    private StavesHooks() {
    }

    public static void init() {
        // A bolt knows where it struck, which makes head shots possible.
        HitRules.hitPoints = source -> source instanceof BoltHit bolt ? bolt.at() : null;
        // A kick sends an enemy's bomb back.
        Kick.EXTRAS.add(Shots::kick);
        // Bolts pass their caster's own side: a herd's, or the players' friends. Player against player is up to staves.
        CasterRules.sparing((caster, target) -> !(caster instanceof Player && target instanceof Player)
                && Shots.sameSide(caster, target));
        // Some spells turn gold into damage.
        Purse.set(new Purse.Source() {
            @Override
            public int get(Player player) {
                return Gold.get(player);
            }

            @Override
            public void spend(ServerPlayer player, int gold) {
                Gold.spend(player, gold);
            }
        });
    }
}
