package dev.arcana.world.rest;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.run.Runs;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The hearts of the rest rooms: each raises the player's maximum health a little for the rest of the run. */
public final class Hearts {

    /** Of a player's 100 health. */
    public static final int EXTRA_HEALTH = 8;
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

    static void take(ServerPlayer player) {
        Runs.state(player.level().getServer()).addHeart(player.getUUID());
        apply(player);
        player.setHealth(player.getMaxHealth());
    }

    /** Brings the maximum in line with the hearts taken in this run. */
    public static void apply(ServerPlayer player) {
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            return;
        }
        int hearts = Runs.state(player.level().getServer()).hearts(player.getUUID());
        if (hearts == 0) {
            health.removeModifier(MODIFIER);
        } else {
            // Saved with the player, so that health above the normal maximum survives leaving and coming back.
            health.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, hearts * EXTRA_HEALTH,
                    AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
