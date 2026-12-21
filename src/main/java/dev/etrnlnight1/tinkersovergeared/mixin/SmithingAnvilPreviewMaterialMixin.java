package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.block.entity.AbstractSmithingAnvilBlockEntity;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.stirdrem.overgeared.screen.AbstractSmithingAnvilMenu;
import net.stirdrem.overgeared.util.items.RecipeWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Resolves generic Tinkers part material for Overgeared's translucent crafting preview. */
@Mixin(value = AbstractSmithingAnvilMenu.class, remap = false)
abstract class SmithingAnvilPreviewMaterialMixin {
    @Shadow @Final public AbstractSmithingAnvilBlockEntity blockEntity;

    @Redirect(method = "getGhostResult", at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack tinkersOvergeared$resolvePreviewMaterial(ForgingRecipe recipe,
            HolderLookup.Provider registries) {
        return ForgeMaterialResolver.resolveDynamicResultItem(recipe,
                new RecipeWrapper(blockEntity.getItemHandler()), registries);
    }
}
