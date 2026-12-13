package dev.arcana.staves.item;

import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * A staff fires one shot per trigger pull, the way a Noita wand does: a tap fires the next spell in
 * the row, and holding right-click keeps pulling, one shot every time the cast delay is over.
 * Between shots the staff remembers its place in the row; after the last spell it recharges and
 * starts again from the first.
 *
 * <p>Implements {@link FabricItem} explicitly (Fabric also injects it into {@link Item}; naming it
 * here is harmless) so the re-equip dip can be switched off, see below.
 */
public class StaffItem extends Item implements FabricItem {
    private final StaffTier tier;

    public StaffItem(Item.Properties properties, StaffTier tier) {
        super(properties);
        this.tier = tier;
    }

    public StaffTier tier() {
        return tier;
    }

    /** Right-click: fire the first shot now and start "using" the staff so holding keeps firing. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
        if (Spells.deck(data.spells()).isEmpty()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.literal("This staff has no spells. Press I to add some."));
            }
            return InteractionResult.FAIL;
        }
        // Both sides start using the item, so the client keeps sending "still holding" to the server.
        player.startUsingItem(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            String blocked = CastManager.blockedReason(data, level.getGameTime());
            if (blocked != null) {
                // Still waiting: say why (red line + click). Holding on keeps trying, so it fires once ready.
                CastManager.refuse(serverPlayer, blocked);
            } else {
                CastManager.tryFire(serverPlayer, stack, tier);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Called every tick while right-click is held. The staff decides for itself whether it is ready. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseTicks) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            CastManager.tryFire(player, stack, tier);
        }
    }

    /** Effectively "until released" (the same trick a bow uses). */
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return APPROXIMATELY_INFINITE_USE_DURATION;
    }

    /** No bow-draw or eating pose; the hold pose comes from the item model. */
    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    /**
     * The staff's component changes after every shot (mana, position in the row). Without this the
     * held item would dip and re-rise on every shot.
     */
    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }
}
