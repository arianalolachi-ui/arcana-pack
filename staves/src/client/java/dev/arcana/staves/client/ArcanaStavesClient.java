package dev.arcana.staves.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.client.dev.DevTools;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import java.util.List;

public class ArcanaStavesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // I (rebindable under Controls, "Arcana") opens the staff screen for the staff in the main hand.
        KeyMapping.Category category = KeyMapping.Category.register(ArcanaStaves.id("main"));
        KeyMapping openStaff = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.arcana_staves.open_staff", InputConstants.KEY_I, category));
        ClientTickEvents.END_CLIENT_TICK.register(StaffSwing::tickTrails); // swing swish
        ClientTickEvents.END_CLIENT_TICK.register(TasselPhysics::tick); // cloth on staff tassels
        ClientTickEvents.END_CLIENT_TICK.register(StaffAmbient::tick);
        SparkArcs.init(); // spark bolts drawn as small lightning
        StaffStarParticle.init(); // stars falling off held staves
        AimParticle.init();
        GlowParticle.init(); // the light most bolts are drawn with
        StaffControls.init(); // cast / aim mouse buttons (ControlOptions)
        KickControls.init(category); // F, or left click without a staff in hand
        KickAnimation.init();
        ScreenShake.init(); // explosions and angry gods
        InteractHighlight.init(); // outline only usable blocks; the item you aim at on the ground glows
        PickUpControls.init(); // and the use key takes it
        dev.arcana.staves.client.mesh.MeshStaffRenderer.init(); // staves drawn from Blender meshes
        StaffHud.init(); // mana, wait and slot row for the held staff, top right
        FlightHud.init(); // levitation bar above them
        NoTreeHints.init();
        // A loose spell says in the inventory what it says in the staff screen; its name is there already.
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            SpellDef spell = SpellStack.spell(stack);
            if (spell != null) {
                List<Component> about = StaffScreen.tooltip(spell, SpellStack.uses(stack), false);
                lines.addAll(1, about.subList(1, about.size()));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openStaff.consumeClick()) {
                if (mc.player == null || mc.gui.screen() != null) {
                    continue;
                }
                if (mc.player.getMainHandItem().getItem() instanceof StaffItem) {
                    mc.gui.setScreen(new StaffScreen(openStaff));
                } else {
                    mc.player.sendOverlayMessage(Component.literal("Hold a staff in your main hand to edit it."));
                }
            }
        });
        DevTools.init(); // dev client only: K opens the test menu
    }
}
