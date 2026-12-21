package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.block.custom.BaseSmithingAnvilBlock;
import net.stirdrem.overgeared.block.entity.AbstractSmithingAnvilBlockEntity;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.part.IToolPart;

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

    @Redirect(method = {"craftItem", "hasRecipe", "hasRecipeWithBlueprint"}, at = @At(value = "INVOKE",
            target = "Lnet/stirdrem/overgeared/recipe/ForgingRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack tinkersOvergeared$setResolvedMaterial(ForgingRecipe recipe,
            HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (result.isEmpty() || !ForgeMaterialResolver.isDynamicPart(result)
                || !(result.getItem() instanceof IToolPart part)) {
            return result;
        }
        AbstractSmithingAnvilBlockEntity anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        ItemStack source = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) {
            source = ForgeMaterialResolver.findSourceIngot(anvil.getRenderStack(i));
            if (!source.isEmpty()) break;
        }
        MaterialId material = ForgeMaterialResolver.resolveMaterial(source, part);
        if (material == null) return result;
        part.setMaterial(result, material);
        CustomData.update(DataComponents.CUSTOM_DATA, result,
                tag -> tag.remove(ForgeMaterialResolver.DYNAMIC_MATERIAL));
        return result;
    }

    private String tinkersOvergeared$currentDynamicSource() {
        AbstractSmithingAnvilBlockEntity anvil = (AbstractSmithingAnvilBlockEntity) (Object) this;
        try {
            var recipe = anvil.getCurrentRecipe();
            if (recipe.isEmpty() || !ForgeMaterialResolver.isDynamicPart(
                    recipe.get().getResultItem(anvil.getLevel().registryAccess()))) return null;
        } catch (RuntimeException exception) {
            return null;
        }
        for (int i = 0; i < 9; i++) {
            String source = anvil.getRenderStack(i).get(dev.etrnlnight1.tinkersovergeared.TinkersOvergeared.HEATED_SOURCE_ITEM);
            if (source != null) return source;
        }
        return null;
    }
}
