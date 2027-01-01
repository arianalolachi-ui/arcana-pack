package dev.arcana.bestiary.client.mixin;

import dev.arcana.bestiary.client.PlayerShapes;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A player who is a sheep looks like one in the world. Their own hands still ask for the player. */
@Mixin(LevelExtractor.class)
public abstract class PlayerShapeMixin {

    @ModifyArg(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private Entity arcana$shape(Entity entity) {
        ArcanaEnemy shape = entity instanceof Player player ? PlayerShapes.of(player) : null;
        return shape != null ? shape : entity;
    }
}
