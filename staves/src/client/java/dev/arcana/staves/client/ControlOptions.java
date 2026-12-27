package dev.arcana.staves.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.arcana.staves.ArcanaStaves;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * This player's staff controls, saved in {@code config/arcana_staves-client.json}. One mouse button casts (hold to
 * keep casting); the other shows the next spell's predicted path while held and casts it when let go
 * (client/StaffControls, client/AimPreview).
 * <ul>
 *   <li>default: right click casts, left click aims;</li>
 *   <li>swapped ("left click casts"): left click casts, right click aims.</li>
 * </ul>
 */
public final class ControlOptions {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("arcana_staves-client.json");

    private static boolean leftClickCasts = false;

    private ControlOptions() {
    }

    public static boolean leftClickCasts() {
        return leftClickCasts;
    }

    public static void setLeftClickCasts(boolean on) {
        leftClickCasts = on;
        save();
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            leftClickCasts = o.has("left_click_casts") && o.get("left_click_casts").getAsBoolean();
        } catch (IOException | RuntimeException e) {
            ArcanaStaves.LOGGER.warn("Could not read {}, using default controls", FILE, e);
        }
    }

    private static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("left_click_casts", leftClickCasts);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, o + "\n");
        } catch (IOException e) {
            ArcanaStaves.LOGGER.warn("Could not save {}", FILE, e);
        }
    }
}
