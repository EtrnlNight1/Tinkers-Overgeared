package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.MappedPartRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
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
import slimeknights.tconstruct.tables.block.entity.inventory.TinkerStationContainerWrapper;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

import javax.annotation.Nullable;

/** Applies part quality after whichever native Tinkers builder recipe is selected. */
@Mixin(TinkerStationBlockEntity.class)
abstract class TinkerStationQualityMixin {
    @Shadow @Final private TinkerStationContainerWrapper inventoryWrapper;
    @Shadow @Nullable private LazyToolStack result;

    @Inject(method = "calcResult", at = @At("RETURN"), cancellable = true)
    private void tinkersOvergeared$applyPartQuality(@Nullable Player player,
                                                    CallbackInfoReturnable<ItemStack> cir) {
        ItemStack original = cir.getReturnValue();
        // The tool slot is empty during first assembly. Only skip when modifying
        // an existing tool, since quality belongs to the parts being assembled.
        if (original.isEmpty() || !inventoryWrapper.getTinkerableStack().isEmpty()) return;

        int sum = 0;
        boolean hasQuality = false;
        int partCount = 0;
        for (int i = 0; i < inventoryWrapper.getInputCount(); i++) {
            ItemStack part = inventoryWrapper.getInput(i);
            if (part.isEmpty()) continue;
            partCount++;
            String quality = MappedPartRecipe.getQuality(part);
            if (quality != null) {
                hasQuality = true;
                sum += MappedPartRecipe.qualityValue(quality);
            }
        }
        if (!hasQuality || partCount == 0) return;
        sum = MappedPartRecipe.applyUnpolishedPenalty(sum, inventoryWrapper, partCount);

        ItemStack stack = original.copy();
        CustomData current = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        CompoundTag tag = current == null ? new CompoundTag() : current.copyTag();
        if (tag.contains("tinkers_overgeared_quality_sum")) return;
        tag.putInt("tinkers_overgeared_quality_sum", sum);
        tag.putInt("tinkers_overgeared_quality_parts", partCount);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(tag));
        MappedPartRecipe.applyOvergearedQuality(stack,
                Math.max(0, Math.min(4, Math.round((float) sum / partCount))));

        result = LazyToolStack.from(stack);
        cir.setReturnValue(stack);
    }
}
