package dev.arcana.staves.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.arcana.staves.rules.MinecraftFeatures;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Minecraft's own recipes match nothing, wherever they are used: the inventory's grid, workbenches, crafters, furnaces,
 * campfires (rules/MinecraftFeatures). Recipes of our own still do.
 */
@Mixin(RecipeManager.class)
public abstract class MinecraftRecipesMixin {

    @ModifyReturnValue(method = "getRecipeFor*", at = @At("RETURN"))
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> arcana$ownRecipesOnly(
            Optional<RecipeHolder<T>> found, RecipeType<T> type, I input, Level level) {
        return found.filter(recipe -> !MinecraftFeatures.isOut(recipe.id().identifier(), level));
    }
}
