package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.MappedPartRecipe;
import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.tables.block.entity.inventory.TinkerStationContainerWrapper;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

import javax.annotation.Nullable;

/** Applies part quality after whichever native Tinkers builder recipe is selected. */
@Mixin(TinkerStationBlockEntity.class)
abstract class TinkerStationQualityMixin {
    @Shadow @Final private TinkerStationContainerWrapper inventoryWrapper;
    @Shadow @Nullable private LazyToolStack result;
    @Shadow @Nullable private ITinkerStationRecipe lastRecipe;

    @Inject(method = "calcResult", at = @At("RETURN"), cancellable = true)
    private void tinkersOvergeared$applyPartQuality(@Nullable Player player,
                                                    CallbackInfoReturnable<ItemStack> cir) {
        ItemStack original = cir.getReturnValue();
        // The tool slot is empty during first assembly. Only skip when modifying
        // an existing tool, since quality belongs to the parts being assembled.
        if (original.isEmpty() || !inventoryWrapper.getTinkerableStack().isEmpty()) return;

        int partCount = lastRecipe instanceof ToolBuildingRecipe building
                ? building.getToolParts().size()
                : (lastRecipe instanceof MappedPartRecipe mapped ? mapped.building().getToolParts().size() : 0);
        if (partCount <= 0) return;

        ItemStack stack = original.copy();
        boolean hasCreators = TinkersOvergeared.setAssembledCreators(stack, inventoryWrapper, partCount);
        int sum = 0;
        boolean hasQuality = false;
        for (int i = 0; i < Math.min(partCount, inventoryWrapper.getInputCount()); i++) {
            ItemStack part = inventoryWrapper.getInput(i);
            if (part.isEmpty()) continue;
            String quality = MappedPartRecipe.getQuality(part);
            if (quality != null) {
                hasQuality = true;
                sum += MappedPartRecipe.qualityValue(quality);
            }
        }
        if (!hasQuality) {
            if (hasCreators) {
                result = LazyToolStack.from(stack);
                cir.setReturnValue(stack);
            }
            return;
        }
        sum = MappedPartRecipe.applyUnpolishedPenalty(sum, inventoryWrapper, partCount);

        CustomData current = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        CompoundTag tag = current == null ? new CompoundTag() : current.copyTag();
        if (tag.contains("tinkers_overgeared_quality_sum")) return;
        tag.putInt("tinkers_overgeared_quality_sum", sum);
        tag.putInt("tinkers_overgeared_quality_parts", partCount);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(tag));
        int qualityTier = Math.max(0, Math.min(4, Math.round((float) sum / partCount)));
        stack.set(TinkersOvergeared.ASSEMBLED_QUALITY, qualityTier);
        MappedPartRecipe.applyOvergearedQuality(stack, qualityTier);

        result = LazyToolStack.from(stack);
        cir.setReturnValue(stack);
    }
}
