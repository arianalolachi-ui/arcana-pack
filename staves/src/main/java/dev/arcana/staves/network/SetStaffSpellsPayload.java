package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Client to server: "this is the new spell row of the staff in my main hand", sent by the staff screen after
 * every change. The server checks it (a staff in hand, no more slots than the staff has, only known spells)
 * and saves it; as with {@code /staff set}, the staff goes back to its first slot.
 *
 * @param spells spell id per slot, "" for an empty slot
 */
public record SetStaffSpellsPayload(List<String> spells) implements CustomPacketPayload {

    /** More than any tier has; anything longer is cut off when decoding. */
    private static final int MAX_SLOTS = 32;

    public static final Type<SetStaffSpellsPayload> TYPE = new Type<>(ArcanaStaves.id("set_staff_spells"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetStaffSpellsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(MAX_SLOTS)), SetStaffSpellsPayload::spells,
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

    private static void apply(ServerPlayer player, SetStaffSpellsPayload payload) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StaffItem staff)) {
            return;
        }
        int capacity = staff.tier().stats().capacity();
        List<String> clean = new ArrayList<>();
        for (int i = 0; i < Math.min(capacity, payload.spells().size()); i++) {
            String id = payload.spells().get(i);
            clean.add(Spells.get(id) != null ? id : "");
        }
        while (!clean.isEmpty() && clean.getLast().isEmpty()) {
            clean.removeLast();
        }
        StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
        if (!data.spells().equals(clean)) {
            stack.set(ModComponents.STAFF_DATA, data.withSpells(clean));
        }
    }
}
