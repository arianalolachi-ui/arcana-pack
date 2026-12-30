package dev.arcana.staves.network;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.SpellDef;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client to server: "this is the new spell row of the staff in my main hand", sent by the staff screen after
 * every change. The server checks it (a staff in hand, no more slots than the staff has, only known spells)
 * and saves it; as with {@code /staff set}, the staff goes back to its first slot.
 *
 * @param spells spell id per slot, "" for an empty slot
 * @param from   per slot, the slot (0-based) the spell was in before this change, so that it keeps the uses it has left;
 *               -1 for a fresh one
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
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StaffItem)) {
            return;
        }
        int capacity = StaffStack.stats(stack).capacity();
        StaffData data = StaffStack.data(stack);
        List<String> clean = new ArrayList<>();
        List<Integer> uses = new ArrayList<>();
        Set<Integer> moved = new HashSet<>(); // each old slot gives its spell away once
        for (int i = 0; i < Math.min(capacity, payload.spells().size()); i++) {
            SpellDef def = Spells.get(payload.spells().get(i));
            int from = i < payload.from().size() ? payload.from().get(i) : -1;
            boolean old = def != null && from >= 0 && from < data.spells().size()
                    && data.spells().get(from).equals(def.id()) && moved.add(from);
            clean.add(def == null ? "" : def.id());
            uses.add(old ? data.usesLeft(from) : def == null ? SpellDef.UNLIMITED : def.maxUses());
        }
        while (!clean.isEmpty() && clean.getLast().isEmpty()) {
            clean.removeLast();
            uses.removeLast();
        }
        StaffData edited = data.withSpells(clean, uses);
        if (!data.spells().equals(clean) || !data.filledSlots().stream()
                .allMatch(slot -> data.usesLeft(slot) == edited.usesLeft(slot))) {
            StaffStack.setData(stack, edited);
            stack.set(ModComponents.EDITED, true);
        }
    }
}
