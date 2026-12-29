package dev.arcana.bestiary.mixin;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.saveddata.SavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Ender Dragon is gone with the other Minecraft mobs, and the way home from the End opens only when it dies. So
 * where the game would make a new dragon, the fight counts as won: the exit portal opens and the boss bar goes away.
 */
@Mixin(EnderDragonFight.class)
public abstract class EnderDragonFightMixin {
    @Shadow private ServerLevel level;
    @Shadow private ServerBossEvent dragonEvent;
    @Shadow private boolean dragonKilled;
    @Shadow private boolean hasPreviouslyKilledDragon;

    @Shadow protected abstract boolean hasActiveExitPortal();

    @Shadow protected abstract void spawnExitPortal(boolean active);

    @Inject(method = "findOrCreateDragon", at = @At("HEAD"), cancellable = true)
    private void arcana$noDragon(CallbackInfo ci) {
        if (!level.getDragons().isEmpty()) {
            return; // summoned by a command
        }
        if (!hasActiveExitPortal()) {
            spawnExitPortal(true);
        }
        dragonEvent.setVisible(false);
        dragonKilled = true;
        hasPreviouslyKilledDragon = true;
        ((SavedData) (Object) this).setDirty();
        ci.cancel();
    }
}
