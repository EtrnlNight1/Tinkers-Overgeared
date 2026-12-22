package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;

import java.util.Objects;

/** A viewer variant tied to the synchronized dynamic recipe whose runtime behavior it describes. */
public record RecipeFamilyVariant(ResourceLocation baseRecipeId, RecipeHolder<ForgingRecipe> displayVariant) {
    public RecipeFamilyVariant {
        Objects.requireNonNull(baseRecipeId, "baseRecipeId");
        Objects.requireNonNull(displayVariant, "displayVariant");
    }
}
