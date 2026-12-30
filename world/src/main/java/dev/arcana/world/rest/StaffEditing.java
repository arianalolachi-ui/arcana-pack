package dev.arcana.world.rest;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.RestRoom;
import net.minecraft.world.entity.player.Player;

/**
 * As in Noita the spells of a staff can only be changed in a rest room. That holds in the descent; in any other
 * dimension, for testing, they can be changed anywhere. Staffs themselves are picked up, dropped and swapped freely.
 * Works on both sides: it only looks at where the player is and at two of their perks.
 */
public final class StaffEditing {

    private StaffEditing() {
    }

    public static boolean allowed(Player player) {
        // The dead, who watch someone, come first: no perk lets them.
        if (player.isSpectator() || PerkManager.has(player, Perks.SEALED_STAVES)) {
            return false;
        }
        if (PerkManager.has(player, Perks.POCKET_WORKSHOP)
                || !player.level().dimension().equals(ArcanaWorld.DESCENT)) {
            return true;
        }
        int slot = Descent.slotAt(player.blockPosition().getZ());
        int world = Descent.worldAt(player.blockPosition().getX());
        for (int i = 0; slot >= 0 && i < Descent.LAYERS; i++) {
            if (new RestRoom(i).inHall(player.getX() - Descent.originX(world), player.getY(),
                    player.getZ() - Descent.originZ(slot))) {
                return true;
            }
        }
        return false;
    }
}
