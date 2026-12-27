package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Client to server: "cast with the staff in my main hand", for the mouse buttons that don't go through vanilla item
 * use (client/StaffControls): sent every tick while the casting button is held when that is left click, and once
 * when the aim button is let go. The server applies the same checks as right-click casting.
 *
 * @param fresh true for a new press (or an aimed release): if the staff isn't ready, say why. Repeats while held
 *              just fire once the staff is ready, without repeating the message.
 */
public record CastPayload(boolean fresh) implements CustomPacketPayload {

    public static final Type<CastPayload> TYPE = new Type<>(ArcanaStaves.id("cast"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, CastPayload::fresh, CastPayload::new);

    @Override
    public Type<CastPayload> type() {
        return TYPE;
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> cast(context.player(), payload.fresh()));
    }

    private static void cast(ServerPlayer player, boolean fresh) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StaffItem staff) || player.isSpectator()) {
            return;
        }
        StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
        if (Spells.deck(data.spells()).isEmpty()) {
            if (fresh) {
                player.sendOverlayMessage(Component.literal("This staff has no spells. Press I to add some."));
            }
            return;
        }
        String blocked = CastManager.blockedReason(data, player.level().getGameTime());
        if (blocked != null) {
            if (fresh) {
                CastManager.refuse(player, blocked);
            }
            return;
        }
        CastManager.tryFire(player, stack, staff.tier());
    }
}
