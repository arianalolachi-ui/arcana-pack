package dev.arcana.staves.client.dev;

import dev.arcana.staves.ArcanaStaves;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/**
 * Dev-only tools. Registered only when the game runs from the dev environment ({@code ./gradlew runClient}), so
 * players never see them; {@code -Darcana.devtools=true} turns them on in a normal install too.
 *
 * <p>K (rebindable under Controls, "Arcana (dev)") opens {@link DevTestScreen}.
 */
public final class DevTools {

    private DevTools() {
    }

    public static boolean enabled() {
        return FabricLoader.getInstance().isDevelopmentEnvironment() || Boolean.getBoolean("arcana.devtools");
    }

    public static void init() {
        if (!enabled()) {
            return;
        }
        KeyMapping.Category category = KeyMapping.Category.register(ArcanaStaves.id("dev"));
        KeyMapping open = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.arcana_staves.dev_tests", InputConstants.KEY_K, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.player != null && mc.gui.screen() == null) {
                    mc.gui.setScreen(new DevTestScreen());
                }
            }
        });
        ArcanaStaves.LOGGER.info("Arcana dev tools on: press K in game for the test menu");
    }
}
