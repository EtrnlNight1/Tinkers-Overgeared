package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;

import java.util.List;

/**
 * Shallowly immutable recipe snapshot supplied to a viewer recipe-family provider. The lists cannot be
 * modified, but recipe values and their ingredient/output objects are shared; providers must treat them as
 * read-only and create new recipe instances for display variants.
 */
public record RecipeFamilyContext(List<RecipeHolder<ForgingRecipe>> dynamicRecipes,
                                  List<RecipeHolder<ForgingRecipe>> allRecipes) {
    public RecipeFamilyContext {
        dynamicRecipes = List.copyOf(dynamicRecipes);
        allRecipes = List.copyOf(allRecipes);
    }
}
