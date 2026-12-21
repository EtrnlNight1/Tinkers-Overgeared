package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolves the Tinkers material from the ingot used by a generic Overgeared forge recipe. */
@Mixin(value = ForgingRecipe.class, remap = false)
abstract class OvergearedForgingMaterialMixin {
    @Inject(method = "matches", at = @At("RETURN"), cancellable = true, remap = false)
    private void tinkersOvergeared$requireSupportedMaterial(RecipeInput input, Level level,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        ForgingRecipe recipe = (ForgingRecipe) (Object) this;
        ItemStack preview = recipe.getResultItem(level.registryAccess());
        if (!ForgeMaterialResolver.isDynamicPart(preview)) return;
        if (ForgeMaterialResolver.resolveDynamicRecipeMaterial(recipe, input, level.registryAccess()) == null) {
            cir.setReturnValue(false);
        }
    }
}
