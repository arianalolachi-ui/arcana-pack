package dev.arcana.perks.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.PerkRun;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.Map;

/** The world's {@link PerkRun}, saved with it. A new world starts a run with the world's seed. */
public final class RunData extends SavedData {

    public static final Codec<PerkRun> RUN_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("seed").forGetter(PerkRun::seed),
            Codec.INT.optionalFieldOf("altar_next", 0).forGetter(PerkRun::altarNext),
            Codec.INT.optionalFieldOf("reroll_next", 0).forGetter(PerkRun::rerollNext),
            Codec.INT.optionalFieldOf("rerolls", 0).forGetter(PerkRun::rerolls),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf()).fieldOf("taken").forGetter(PerkRun::taken),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.DOUBLE).optionalFieldOf("health_gained", Map.of())
                    .forGetter(PerkRun::healthGained)
    ).apply(i, PerkRun::new));

    /** The data fixer type is a formality: this data has no older vanilla format to be updated from. */
    private static final SavedDataType<RunData> TYPE = new SavedDataType<>(ArcanaPerks.id("run"), RunData::new,
            RUN_CODEC.xmap(RunData::new, data -> data.run), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private PerkRun run;

    private RunData() {
    }

    private RunData(PerkRun run) {
        this.run = run;
    }

    static RunData of(MinecraftServer server) {
        RunData data = server.getDataStorage().computeIfAbsent(TYPE);
        if (data.run == null) {
            data.start(server.overworld().getSeed());
        }
        return data;
    }

    PerkRun run() {
        return run;
    }

    void start(long seed) {
        run = new PerkRun(seed);
        setDirty();
    }
}
