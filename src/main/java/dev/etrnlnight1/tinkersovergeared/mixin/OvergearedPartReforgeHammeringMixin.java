package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.stirdrem.overgeared.block.entity.AbstractSmithingAnvilBlockEntity;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.stirdrem.overgeared.util.items.RecipeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Uses the matching part recipe's hit count when reforging a Tinkers part. */
@Mixin(value = AbstractSmithingAnvilBlockEntity.class, remap = false)
abstract class OvergearedPartReforgeHammeringMixin {
    @Redirect(method = {"increaseForgingProgress", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getHammeringRequired()I"), remap = false)
    private int tinkersOvergeared$usePartRecipeHammering(ForgingRecipe recipe) {
        AbstractSmithingAnvilBlockEntity anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        if (anvil.getLevel() == null) return recipe.getHammeringRequired();
        return ForgeMaterialResolver.reforgeHammeringRequired(recipe,
                new RecipeWrapper(anvil.getItemHandler()), anvil.getLevel());
    }
}
