package dev.arcana.bestiary.health;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.PlayerRules;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * Gives players the pack's health instead of Minecraft's (docs/DESIGN.md section 3b), and the switch that turns it off
 * for tests: {@code /gamerule arcana_bestiary:player_health false}. What a hit takes is in {@link HitRules}.
 *
 * <p>The base value of a player's max health says which rules they are on. The game saves it with the player and sends
 * it to the client, so nothing else is stored or sent. Raise a player's maximum with an attribute modifier, never by
 * changing the base.
 *
 * <p>{@code player.heal} counts in Minecraft's half-hearts, like everything of the game's own that heals. To heal a
 * number of our points, set the health.
 */
public final class PlayerHealth {

    /** On by default, kept with the world. */
    public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(ArcanaBestiary.id("player_health"));

    private PlayerHealth() {
    }

    public static void init() {
        ServerPlayerEvents.JOIN.register(PlayerHealth::apply);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> apply(newPlayer));
        GameRuleEvents.changeCallback(RULE).register(
                (on, server) -> server.getPlayerList().getPlayers().forEach(PlayerHealth::apply));
    }

    /** Whether the pack's health rules are on in this world. */
    public static boolean isOn(ServerLevel level) {
        return level.getGameRules().get(RULE);
    }

    /** Whether this is a player on the pack's rules. Works on the client too. */
    public static boolean has(LivingEntity entity) {
        return entity instanceof Player player
                && player.getAttributeBaseValue(Attributes.MAX_HEALTH) == PlayerRules.MAX_HEALTH;
    }

    /** Puts a player on the rules this world uses. They stay as hurt as they were: half health is still half. */
    public static void apply(ServerPlayer player) {
        boolean on = isOn(player.level());
        // Falling does nothing at all, not even the crack of a hard landing.
        setBase(player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER), on ? 0.0
                : Attributes.FALL_DAMAGE_MULTIPLIER.value().getDefaultValue());
        setBase(player.getAttribute(Attributes.BURNING_TIME), on ? PlayerRules.BURNING_TIME
                : Attributes.BURNING_TIME.value().getDefaultValue());
        if (on == has(player)) {
            return;
        }
        float share = player.getHealth() / player.getMaxHealth();
        setBase(player.getAttribute(Attributes.MAX_HEALTH), on ? PlayerRules.MAX_HEALTH
                : Attributes.MAX_HEALTH.value().getDefaultValue());
        player.setHealth(share * player.getMaxHealth());
    }

    private static void setBase(AttributeInstance attribute, double value) {
        if (attribute != null) {
            attribute.setBaseValue(value);
        }
    }
}
