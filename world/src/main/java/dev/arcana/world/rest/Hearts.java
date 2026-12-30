package dev.arcana.world.rest;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.HeartRules;
import dev.arcana.world.run.RunPerks;
import dev.arcana.world.run.Runs;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Hearts raise the player's maximum health for the rest of the run: a little in rest rooms, more when found in the caves. */
public final class Hearts {

    private static final Identifier MODIFIER = ArcanaWorld.id("rest_hearts");

    private Hearts() {
    }

    public static void init() {
        ServerPlayerEvents.JOIN.register(Hearts::apply);
        ServerPlayerEvents.AFTER_RESPAWN.register((before, after, alive) -> {
            apply(after);
            if (!alive) {
                after.setHealth(after.getMaxHealth());
            }
        });
    }

    /** The heart of a rest room: heals to full as well. */
    static void takeRest(ServerPlayer player) {
        add(player, HeartRules.REST);
        player.setHealth(player.getMaxHealth());
    }

    /** A heart found in the caves. As in Noita it doesn't heal. Returns what it was worth. */
    static double takeFound(ServerPlayer player) {
        double worth = RunPerks.foundHeart(player.level().getServer());
        add(player, worth);
        return worth;
    }

    private static void add(ServerPlayer player, double amount) {
        Runs.state(player.level().getServer()).addExtraHealth(player.getUUID(), amount);
        apply(player);
    }

    /** Brings the maximum in line with the hearts taken in this run. */
    public static void apply(ServerPlayer player) {
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            return;
        }
        double extra = Runs.state(player.level().getServer()).extraHealth(player.getUUID());
        if (extra == 0) {
            health.removeModifier(MODIFIER);
        } else {
            // Saved with the player, so that health above the normal maximum survives leaving and coming back.
            health.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, extra,
                    AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
