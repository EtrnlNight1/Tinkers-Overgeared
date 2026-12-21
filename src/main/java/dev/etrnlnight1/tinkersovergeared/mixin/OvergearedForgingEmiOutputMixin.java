package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Removes the dynamic-only marker from Overgeared's static EMI output placeholder. */
@Pseudo
@Mixin(targets = "net.stirdrem.overgeared.compat.emi.ForgingEmiRecipe", remap = false)
abstract class OvergearedForgingEmiOutputMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            remap = false), remap = false, require = 0)
    private ItemStack tinkersOvergeared$removeDynamicMarker(ForgingRecipe recipe,
            HolderLookup.Provider registries) {
        return ForgeMaterialResolver.resolveEmiPreview(recipe.getResultItem(registries));
    }
}
