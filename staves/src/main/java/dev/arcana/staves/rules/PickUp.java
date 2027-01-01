package dev.arcana.staves.rules;

import dev.arcana.staves.cast.Thralls;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.item.SpellItem;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.mixin.ItemEntityAccessor;
import dev.arcana.staves.network.PickUpPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Items on the ground are picked up with the use key, as in Noita, not by walking over them. With no room left, the
 * item changes places with the one in your hand. Only what is in the item tag {@code arcana_staves:touch_pickup} still
 * comes by touch, as gold and hearts do there. A staff on the ground never vanishes.
 *
 * <p>The client looks for the item you aim at (client/InteractHighlight) and names it here. Creative keeps Minecraft's
 * way, and so does everyone with the game rule of {@link MinecraftFeatures} on.
 */
public final class PickUp {

    public static final TagKey<Item> BY_TOUCH = TagKey.create(Registries.ITEM, ArcanaStaves.id("touch_pickup"));

    /** How far away an item can be aimed at, in blocks from the eye. */
    public static final double RANGE = 4.5;
    /** What the server allows on top, for things that moved on the way. */
    private static final double LAG = 1.5;
    /** Minecraft's mark for an item that nobody may take. */
    private static final int NEVER = 32767;

    private PickUp() {
    }

    public static void init() {
        PickUpPayload.init();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity item && item.getItem().getItem() instanceof StaffItem) {
                item.setUnlimitedLifetime();
            }
        });
    }

    /** Whether this player takes this item with the key, rather than by touching it. Works on both sides. */
    public static boolean needsKey(Player player, ItemStack stack) {
        return !player.isCreative() && !player.isSpectator() && !MinecraftFeatures.areOn(player) && !stack.is(BY_TOUCH);
    }

    /** Loose spells have a stock of their own size: a full one takes no more, and nothing is swapped. */
    public static boolean noRoom(Player player, ItemStack stack) {
        return stack.getItem() instanceof SpellItem && !SpellStock.hasRoom(player);
    }

    /** Whether taking this means giving up what is in the hand. */
    public static boolean swaps(Player player, ItemStack stack) {
        return !(stack.getItem() instanceof SpellItem) && player.getInventory().getFreeSlot() < 0 && player.getInventory().getSlotWithRemainingSpace(stack) < 0;
    }

    /** The player asks for an item on the ground. Returns whether they got it. */
    public static boolean take(ServerPlayer player, ItemEntity item) {
        ItemStack stack = item.getItem();
        if (!item.isAlive() || !player.isAlive() || item.level() != player.level() || !needsKey(player, stack)
                || noRoom(player, stack) || Thralls.isChanged(player)
                || ((ItemEntityAccessor) item).arcana$pickupDelay() == NEVER
                || item.getBoundingBox().distanceToSqr(player.getEyePosition()) > (RANGE + LAG) * (RANGE + LAG)) {
            return false;
        }
        Item kind = stack.getItem();
        int count = stack.getCount();
        ItemStack rest = stack.copy();
        if (stack.getItem() instanceof SpellItem) {
            SpellStock.give(player, rest);
            rest = ItemStack.EMPTY;
        } else if (swaps(player, stack)) {
            player.stopUsingItem();
            ItemStack held = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, rest);
            rest = held;
        } else {
            player.getInventory().add(rest);
            count -= rest.getCount();
        }
        player.take(item, count); // it flies to the player, with the usual sound
        player.awardStat(Stats.ITEM_PICKED_UP.get(kind), count);
        player.onItemPickup(item);
        if (rest.isEmpty()) {
            item.discard();
        } else {
            // What is left of the pile, or what was in the hand, lies where the item lay. As a new item: the old one
            // has just flown away on everyone's screen.
            ItemEntity left = new ItemEntity(player.level(), item.getX(), item.getY(), item.getZ(), rest, 0.0, 0.1, 0.0);
            item.discard();
            player.level().addFreshEntity(left);
        }
        return true;
    }
}
