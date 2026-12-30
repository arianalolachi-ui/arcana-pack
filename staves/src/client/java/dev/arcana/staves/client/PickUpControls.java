package dev.arcana.staves.client;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.PickUpPayload;
import dev.arcana.staves.rules.PickUp;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** The use key takes the item on the ground you aim at (rules/PickUp), and a line under the crosshair says so. */
public final class PickUpControls {

    private static final int BELOW_CROSSHAIR = 14;
    private static final int PAD = 3;
    private static final int BACK = 0xA0101018;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB8B8C4;

    private PickUpControls() {
    }

    public static void init() {
        HudElementRegistry.addLast(ArcanaStaves.id("pick_up"), PickUpControls::draw);
    }

    /** The item a press of the use key would take now, or null. */
    private static ItemEntity target(Minecraft mc) {
        ItemEntity item = InteractHighlight.aimedAt();
        return item != null && item.isAlive() && mc.player != null && PickUp.needsKey(mc.player, item.getItem())
                ? item : null;
    }

    /** The use key was pressed: true if that was for an item on the ground (client/mixin/MinecraftStaffControlsMixin). */
    public static boolean use(Minecraft mc) {
        ItemEntity item = target(mc);
        if (item == null) {
            return false;
        }
        ClientPlayNetworking.send(new PickUpPayload(item.getId()));
        // The press is used up: holding on doesn't fire the staff, and letting go doesn't cast an aimed spell.
        mc.options.keyUse.setDown(false);
        return true;
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        ItemEntity item = mc.gui.screen() == null ? target(mc) : null;
        if (item == null) {
            return;
        }
        Component what = describe(item.getItem());
        MutableComponent how = Component.empty().append(mc.options.keyUse.getTranslatedKeyMessage());
        if (PickUp.noRoom(mc.player, item.getItem())) {
            how = Component.literal("No room for another spell");
        } else if (PickUp.swaps(mc.player, item.getItem())) {
            how.append(" to swap your ").append(mc.player.getMainHandItem().getHoverName()).append(" for it");
        } else {
            how.append(" to pick it up");
        }
        int width = Math.max(mc.font.width(what), mc.font.width(how));
        int line = mc.font.lineHeight + 1;
        int centre = g.guiWidth() / 2;
        int y = g.guiHeight() / 2 + BELOW_CROSSHAIR;
        g.fill(centre - width / 2 - PAD, y - PAD, centre + (width + 1) / 2 + PAD, y + 2 * line + PAD - 1, BACK);
        g.centeredText(mc.font, what, centre, y, WHITE);
        g.centeredText(mc.font, how, centre, y + line, GREY);
    }

    /** Its name, how many, and for a staff what it is worth taking for. */
    private static Component describe(ItemStack stack) {
        MutableComponent text = Component.empty().append(stack.getHoverName());
        if (stack.getItem() instanceof StaffItem) {
            StaffStats stats = StaffStack.stats(stack);
            text.append(", " + stats.capacity() + " slots" + (stats.shuffle() ? ", shuffles" : ""));
        } else if (stack.getCount() > 1) {
            text.append(" x" + stack.getCount());
        }
        return text;
    }
}
