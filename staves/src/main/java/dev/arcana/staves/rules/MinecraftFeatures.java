package dev.arcana.staves.rules;

import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import org.jspecify.annotations.Nullable;

/**
 * Minecraft's own progression, which Noita has nothing like (docs/DESIGN.md section 11): crafting and every block that
 * makes or improves items, beds, experience, advancements, building, mining and hitting
 * ({@link NoHandDigging}), loot, gear, buckets and boats ({@link NoMinecraftItems}). All of it is off outside Creative, and one game rule brings it back:
 * {@code /gamerule arcana_staves:minecraft_features true}.
 *
 * <p>Only what is registered under {@code minecraft:} is off. Recipes, blocks and advancements of our own mods work.
 */
public final class MinecraftFeatures {

    /** Off by default, kept with the world. */
    public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(false).category(GameRuleCategory.MISC)
            .buildAndRegister(ArcanaStaves.id("minecraft_features"));

    /** Right-clicking these does nothing, so the item in your hand is used instead. */
    private static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, ArcanaStaves.id("minecraft_only"));

    /** Tells a player's client what the rule says; it doesn't know the world's game rules. */
    private static final AttachmentType<Boolean> ON = AttachmentRegistry.create(ArcanaStaves.id("minecraft_features"),
            it -> it.syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.targetOnly()));

    private MinecraftFeatures() {
    }

    public static void init() {
        ServerPlayerEvents.JOIN.register(MinecraftFeatures::tell);
        ServerPlayerEvents.AFTER_RESPAWN.register((before, after, alive) -> tell(after));
        GameRuleEvents.changeCallback(RULE).register(
                (on, server) -> server.getPlayerList().getPlayers().forEach(MinecraftFeatures::tell));
        // Every orb passes here: furnaces, bottles, fishing, and orbs saved in an older world.
        ServerEntityEvents.ALLOW_LOAD.register(
                (entity, level, reason, fromDisk) -> !(entity instanceof ExperienceOrb) || areOn(level));
    }

    private static void tell(ServerPlayer player) {
        player.setAttached(ON, areOn(player.level()));
    }

    public static boolean areOn(ServerLevel level) {
        return level.getGameRules().get(RULE);
    }

    /** Works on the client too, for its own player. */
    public static boolean areOn(Player player) {
        return player.level() instanceof ServerLevel level ? areOn(level) : player.getAttachedOrElse(ON, false);
    }

    /** Whether this thing of the game's data, a recipe or an advancement, is out of the game here. */
    public static boolean isOut(Identifier id, Level level) {
        return isMinecrafts(id) && level instanceof ServerLevel server
                && !areOn(server);
    }

    private static boolean isMinecrafts(Identifier id) {
        return id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    static boolean isMinecrafts(Item item) {
        return isMinecrafts(BuiltInRegistries.ITEM.getKey(item));
    }

    /** Whether this item does nothing to blocks in this player's hand. Dispensers have no player and still work. */
    public static boolean cannotBuildWith(Item item, @Nullable Player player) {
        return player != null && !player.isCreative() && isMinecrafts(item) && !areOn(player);
    }

    /** Whether right-clicking this block does nothing for this player. */
    public static boolean isOut(BlockBehaviour.BlockStateBase block, Player player) {
        return block.is(BLOCKS) && !areOn(player);
    }
}
