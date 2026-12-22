package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;

import java.util.List;

/** Expands synchronized Overgeared recipe definitions into concrete viewer variants. */
public interface RecipeFamilyProvider extends CompatibilityProvider {
    /**
     * Returns display variants associated with synchronized dynamic recipes. Each {@link RecipeFamilyVariant}
     * must name a dynamic recipe in the supplied context; providers must treat supplied recipe values and their
     * ingredient/output objects as read-only, and should create concrete display results whose IDs are unique
     * across providers. Implementations should be cheap, thread-safe, and side-effect free because viewers can
     * invoke this method independently. This method only expands viewers:
     * the associated server recipe remains responsible for runtime matching and output.
     */
    List<RecipeFamilyVariant> createVariants(RecipeFamilyContext context);
}
