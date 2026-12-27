package dev.arcana.staves.client;

import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.CastPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * Staff mouse controls (ControlOptions picks which button is which):
 * <ul>
 *   <li><b>cast button</b> (right click by default): casts, hold to keep casting. Right click goes through vanilla
 *       item use (StaffItem.use); left click sends {@link CastPayload} every tick it is held.</li>
 *   <li><b>aim button</b> (left click by default): while held, the next spell's predicted path is shown
 *       (AimPreview); letting go casts it.</li>
 * </ul>
 * While a staff is in the main hand, left click never attacks or breaks blocks, and right click doesn't use the item
 * when it is the aim button (client/mixin/MinecraftStaffControlsMixin asks {@link #blocksAttack} and
 * {@link #blocksUse}).
 */
public final class StaffControls {

    private static boolean castDownLast;
    private static boolean aimDownLast;

    private StaffControls() {
    }

    public static void init() {
        ControlOptions.load();
        ClientTickEvents.END_CLIENT_TICK.register(StaffControls::tick);
    }

    private static boolean holdingStaff(Minecraft mc) {
        return mc.player != null && !mc.player.isSpectator()
                && mc.player.getMainHandItem().getItem() instanceof StaffItem;
    }

    /** Left click belongs to the staff (cast or aim) while one is held. */
    public static boolean blocksAttack(Minecraft mc) {
        return holdingStaff(mc);
    }

    /** Right click is the aim button in the swapped layout: no vanilla item use then. */
    public static boolean blocksUse(Minecraft mc) {
        return ControlOptions.leftClickCasts() && holdingStaff(mc);
    }

    private static void tick(Minecraft mc) {
        if (!holdingStaff(mc) || mc.gui.screen() != null || mc.level == null) {
            // Opening a screen or switching items cancels an aim without casting.
            castDownLast = false;
            aimDownLast = false;
            return;
        }
        boolean leftCasts = ControlOptions.leftClickCasts();
        KeyMapping aimKey = leftCasts ? mc.options.keyUse : mc.options.keyAttack;
        ItemStack stack = mc.player.getMainHandItem();

        boolean aimDown = aimKey.isDown();
        if (aimDown) {
            AimPreview.tick(mc, mc.player, stack, (StaffItem) stack.getItem());
        } else if (aimDownLast) {
            ClientPlayNetworking.send(new CastPayload(true)); // let go: cast the aimed spell
        }
        aimDownLast = aimDown;

        if (leftCasts) {
            boolean castDown = mc.options.keyAttack.isDown() && !aimDown;
            if (castDown) {
                ClientPlayNetworking.send(new CastPayload(!castDownLast));
            }
            castDownLast = castDown;
        }
    }
}
