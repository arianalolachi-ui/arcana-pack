package dev.arcana.staves.registry;

import com.mojang.serialization.Codec;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

import java.util.List;

public final class ModComponents {
    // Pattern from the Fabric docs for 26.2: persistent(Codec) + networkSynchronized(StreamCodec).
    public static final DataComponentType<StaffData> STAFF_DATA = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("staff_data"),
            DataComponentType.<StaffData>builder()
                    .persistent(StaffData.CODEC)
                    .networkSynchronized(StaffData.STREAM_CODEC)
                    .build());

    /** A staff's own stats. Staves without it use their tier's: read them through {@link StaffStack#stats}. */
    public static final DataComponentType<StaffStats> STAFF_STATS = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("staff_stats"),
            DataComponentType.<StaffStats>builder()
                    .persistent(StaffStack.STATS_CODEC)
                    .networkSynchronized(StaffStack.STATS_STREAM_CODEC)
                    .build());

    /** Ids of the spells a staff casts with every shot, outside its row. */
    public static final DataComponentType<List<String>> ALWAYS_CAST = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("always_cast"),
            DataComponentType.<List<String>>builder()
                    .persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()))
                    .build());

    /** On a staff whose row a player has changed; one that was only found doesn't have it. */
    public static final DataComponentType<Boolean> EDITED = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("edited"),
            DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** Which spell a loose spell is: see {@link dev.arcana.staves.component.SpellStack}. */
    public static final DataComponentType<String> SPELL = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("spell"),
            DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build());

    /** Uses a loose spell has left; without it, all of them. */
    public static final DataComponentType<Integer> SPELL_USES = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaStaves.id("spell_uses"),
            DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    private ModComponents() {
    }

    /** Touching this class registers the component; the method itself can stay empty. */
    public static void init() {
    }
}
