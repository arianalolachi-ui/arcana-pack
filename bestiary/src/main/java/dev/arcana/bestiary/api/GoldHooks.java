package dev.arcana.bestiary.api;

import dev.arcana.bestiary.engine.GoldRules;
import dev.arcana.bestiary.gold.GoldNugget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/** What another mod may change about gold; the perks mod does. As it stands here, it is the plain rules. */
public interface GoldHooks {

    /** How many times its worth a kill pays. */
    default int killFactor(ServerLevel level, boolean trick) {
        return trick ? GoldRules.TRICK_FACTOR : 1;
    }

    /** Whether a kill leaves blood money, which also heals. */
    default boolean bloodMoney(ServerLevel level, boolean trick) {
        return false;
    }

    /** What a nugget puts into the shared purse when this player takes it. */
    default int value(ServerPlayer player, int amount) {
        return amount;
    }

    /** Whether gold that falls now stays until someone takes it. */
    default boolean lasts(ServerLevel level) {
        return false;
    }

    /** Every tick of a nugget on the ground that can be taken. It may be discarded here. */
    default void lying(ServerLevel level, GoldNugget nugget) {
    }

    /** A nugget was taken ({@code by} someone), or its time ran out ({@code by} is null). */
    default void gone(ServerLevel level, GoldNugget nugget, ServerPlayer by) {
    }

    /**
     * A trick kill, in Noita's sense: no player struck the last blow themselves. Fire, water, a fall into something nasty
     * or another enemy did it. What Noita's compiled part counts exactly is a guess.
     */
    static boolean isTrick(DamageSource source) {
        return !(source.getEntity() instanceof Player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
