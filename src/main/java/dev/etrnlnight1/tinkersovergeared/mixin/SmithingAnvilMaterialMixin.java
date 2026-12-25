package dev.etrnlnight1.tinkersovergeared.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.stirdrem.overgeared.heateditem.HeatedItem;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import dev.etrnlnight1.tinkersovergeared.heat.MaterialCooling;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.block.custom.BaseSmithingAnvilBlock;
import net.stirdrem.overgeared.block.entity.AbstractSmithingAnvilBlockEntity;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.stirdrem.overgeared.util.items.RecipeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sets the mapped part material in Overgeared's real crafting path before quality is applied. */
@Mixin(value = AbstractSmithingAnvilBlockEntity.class, remap = false)
abstract class SmithingAnvilMaterialMixin {
    @Shadow protected int progress;
    @Shadow protected net.stirdrem.overgeared.block.custom.AbstractSmithingAnvil anvilBlock;
    @Shadow public abstract void resetProgress(BaseSmithingAnvilBlock anvilBlock);
    @Unique private String tinkersOvergeared$lastDynamicSource;

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void tinkersOvergeared$resetProgressWhenMetalChanges(Level level, BlockPos pos, BlockState state,
            CallbackInfo ci) {
        String currentSource = tinkersOvergeared$currentDynamicSource();
        if (currentSource != null && tinkersOvergeared$lastDynamicSource != null
                && !currentSource.equals(tinkersOvergeared$lastDynamicSource) && progress > 0) {
            resetProgress(anvilBlock);
        }
        tinkersOvergeared$lastDynamicSource = currentSource;
    }

    // A provider can decline to materialize a previously matched recipe. Stop
    // before Overgeared writes the creator or grade onto an empty result.
    @Inject(method = "craftItem", at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getFailedResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
            cancellable = true, remap = false)
    private void tinkersOvergeared$requireOutput(CallbackInfo ci, @Local(ordinal = 0) ItemStack result) {
        if (result.isEmpty()) ci.cancel();
    }

    @Inject(method = "canInsertItemIntoOutputSlot", at = @At("HEAD"), cancellable = true, remap = false)
    private void tinkersOvergeared$requirePreview(ItemStack result, ForgingRecipe recipe,
            CallbackInfoReturnable<Boolean> cir) {
        if (result.isEmpty()) cir.setReturnValue(false);
    }

    // Overgeared decides quality, failure and heat before extracting one item
    // per grid slot. Inspect that actual output once, with the inputs intact.
    @Inject(method = "craftItem", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/stirdrem/overgeared/util/items/ItemStackHandler;extractItem(IIZ)Lnet/minecraft/world/item/ItemStack;"),
            cancellable = true, remap = false)
    private void tinkersOvergeared$inheritHeat(CallbackInfo ci, @Local ForgingRecipe recipe,
            @Local(ordinal = 0) ItemStack result, @Local(ordinal = 0) int slot) {
        if (slot != 0) return;
        var anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        var level = anvil.getLevel();
        if (level == null || level.isClientSide) return;
        var template = recipe.getResultItem(level.registryAccess());
        if (result.isEmpty()) {
            if (ForgeMaterialResolver.isDynamicPart(template)) ci.cancel();
            return;
        }
        if (recipe.needQuenching() && HeatedItem.isHeated(result) && !HeatedItem.isEternallyHot(result)) {
            MaterialCooling.inherit(result, new RecipeWrapper(anvil.getItemHandler()), level.getGameTime(),
                    ForgeMaterialResolver.isDynamicReforge(template));
        }
        // The preview cannot account for the final grade, maker or cooling time.
        // Never consume inputs when Overgeared would discard an incompatible output.
        var occupied = anvil.getItemHandler().getStackInSlot(10);
        if (!occupied.isEmpty() && !ItemStack.isSameItemSameComponents(occupied, result)) ci.cancel();
    }

    @Redirect(method = {"craftItem", "hasRecipe", "hasRecipeWithBlueprint"}, at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack tinkersOvergeared$setResolvedMaterial(ForgingRecipe recipe,
            HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (result.isEmpty() || !ForgeMaterialResolver.isDynamicPart(result)) {
            return result;
        }
        AbstractSmithingAnvilBlockEntity anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        return ForgeMaterialResolver.resolveDynamicResultItem(recipe,
                new RecipeWrapper(anvil.getItemHandler()), registries);
    }

    private String tinkersOvergeared$currentDynamicSource() {
        AbstractSmithingAnvilBlockEntity anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        for (int i = 0; i < 9; i++) {
            ItemStack input = anvil.getRenderStack(i);
            if (input.isEmpty()) continue;
            String source = input.get(TinkersOvergeared.HEATED_SOURCE_ITEM);
            if (source != null) return source;
            if (input.getItem() instanceof IMaterialItem && HeatedItem.isHeated(input)) {
                return BuiltInRegistries.ITEM.getKey(input.getItem()) + "/" + IMaterialItem.getMaterialFromStack(input);
            }
        }
        return null;
    }
}
