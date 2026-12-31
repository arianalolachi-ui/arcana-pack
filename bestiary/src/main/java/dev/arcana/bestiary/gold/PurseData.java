package dev.arcana.bestiary.gold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.engine.SharedPurse;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The shared purse, saved with the world. */
public final class PurseData extends SavedData {

    public static final Codec<PurseData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("gold").forGetter(d -> d.purse.gold()),
            Codec.BOOL.fieldOf("settled").forGetter(d -> d.purse.settled())
    ).apply(i, (gold, settled) -> new PurseData(new SharedPurse(gold, settled))));

    public static final SavedDataType<PurseData> TYPE = new SavedDataType<>(ArcanaBestiary.id("purse"),
            () -> new PurseData(new SharedPurse()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final SharedPurse purse;

    public PurseData(SharedPurse purse) {
        this.purse = purse;
    }

    public static PurseData of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whoever changes it calls {@link #setDirty}. */
    public SharedPurse purse() {
        return purse;
    }
}
