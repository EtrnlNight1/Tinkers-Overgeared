package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.MappedPartRecipe;
import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.ToolQualityBreakdown;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
        ToolQualityBreakdown breakdown = ToolQualityBreakdown.from(inventoryWrapper, partCount);
        if (!breakdown.hasAnyQuality()) {
            if (hasCreators) {
                result = LazyToolStack.from(stack);
                cir.setReturnValue(stack);
            }
            return;
        }

        // MappedPartRecipe has already applied the shared snapshot and final stats.
        // Use the synced breakdown component as the idempotence marker; legacy custom
        // data alone must not prevent a new output from gaining its explanation.
        if (stack.has(TinkersOvergeared.TOOL_QUALITY_BREAKDOWN)) return;
        breakdown.applyTo(stack);
        int qualityTier = breakdown.finalTier();
        MappedPartRecipe.applyOvergearedQuality(stack, qualityTier);

        result = LazyToolStack.from(stack);
        cir.setReturnValue(stack);
    }
}
