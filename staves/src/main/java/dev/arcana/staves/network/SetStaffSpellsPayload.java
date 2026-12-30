package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Client to server: "this is the new spell row of the staff in my main hand", sent by the staff screen after
 * every change. The server checks it ({@link SpellStock#change}) and saves it; as with {@code /staff set}, the staff
 * goes back to its first slot.
 *
 * @param spells spell id per slot, "" for an empty slot
 * @param from   per slot, where the spell comes from: see {@link dev.arcana.staves.engine.RowChange}
 */
public record SetStaffSpellsPayload(List<String> spells, List<Integer> from) implements CustomPacketPayload {

    /** More than any staff has; anything longer is cut off when decoding. */
    private static final int MAX_SLOTS = 32;

    public static final Type<SetStaffSpellsPayload> TYPE = new Type<>(ArcanaStaves.id("set_staff_spells"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetStaffSpellsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(MAX_SLOTS)), SetStaffSpellsPayload::spells,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_SLOTS)), SetStaffSpellsPayload::from,
            SetStaffSpellsPayload::new);

    @Override
    public Type<SetStaffSpellsPayload> type() {
        return TYPE;
    }

    /** Registers the payload (both sides) and the server's handler. Called from the main initializer. */
    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> apply(context.player(), payload));
    }

    /** Checks the new row and saves it on the staff in the player's main hand. */
    public static void apply(ServerPlayer player, SetStaffSpellsPayload payload) {
        ItemStack staff = player.getMainHandItem();
        if (!(staff.getItem() instanceof StaffItem) || !SpellStock.change(player, staff, payload.spells(), payload.from())) {
            // The client has made the change already: show it what is really there.
            player.inventoryMenu.sendAllDataToRemote();
        }
    }
}
