package dev.etrnlnight1.tinkersovergeared.client.emi;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.etrnlnight1.tinkersovergeared.materials.DynamicForgingRecipeVariants;
import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.stirdrem.overgeared.recipe.ModRecipeTypes;
import net.stirdrem.overgeared.compat.emi.ForgingEmiRecipe;

import java.util.List;

/** Builds client-only EMI recipe variants from the same registered recipe and material data used at runtime. */
public final class DynamicForgingEmiSupport {
    private DynamicForgingEmiSupport() {}

    public static void replaceDynamicEntries(EmiRegistry emi) {
        List<RecipeHolder<ForgingRecipe>> recipes = emi.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.FORGING.get());
        java.util.Set<net.minecraft.resources.ResourceLocation> replaceIds = new java.util.HashSet<>();
        for (RecipeHolder<ForgingRecipe> holder : recipes) {
            ItemStack result = holder.value().getResultItem(null);
            if (ForgeMaterialResolver.isDynamicPart(result)) replaceIds.add(holder.id());
        }
        if (replaceIds.isEmpty()) return;

        emi.removeRecipes(recipe -> replaceIds.contains(recipe.getId()));
        for (RecipeHolder<ForgingRecipe> variant : DynamicForgingRecipeVariants.create(recipes)) {
            emi.addRecipe(new ForgingEmiRecipe(variant));
        }
    }
}
