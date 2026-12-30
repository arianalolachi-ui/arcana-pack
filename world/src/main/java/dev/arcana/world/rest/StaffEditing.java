package dev.arcana.world.rest;

import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.RestRoom;
import net.minecraft.world.entity.player.Player;

/**
 * As in Noita the spells of a staff can only be changed in a rest room. That holds in the descent; in any other
 * dimension, for testing, they can be changed anywhere. Staffs themselves are picked up, dropped and swapped freely. Works on both sides: it only looks at where the player is.
 */
public final class StaffEditing {

    private StaffEditing() {
    }

    public static boolean allowed(Player player) {
        if (player.isSpectator()) {
            return false; // also the dead, who watch someone
        }
        if (!player.level().dimension().equals(ArcanaWorld.DESCENT)) {
            return true;
        }
        int slot = Descent.slotAt(player.blockPosition().getX());
        for (int i = 0; slot >= 0 && i < Descent.LAYERS; i++) {
            if (new RestRoom(i).inHall(player.getX() - Descent.originX(slot), player.getY(), player.getZ())) {
                return true;
            }
        }
        return false;
    }
}
