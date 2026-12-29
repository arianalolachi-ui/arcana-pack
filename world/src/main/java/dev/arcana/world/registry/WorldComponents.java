package dev.arcana.world.registry;

import dev.arcana.world.ArcanaWorld;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

public final class WorldComponents {

    /** Which spell a spell item is. */
    public static final DataComponentType<String> SPELL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaWorld.id("spell"), DataComponentType.<String>builder()
                    .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

    private WorldComponents() {
    }

    public static void init() {
    }
}
