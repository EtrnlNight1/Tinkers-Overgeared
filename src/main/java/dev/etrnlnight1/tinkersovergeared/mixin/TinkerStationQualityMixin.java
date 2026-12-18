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
    private static final ResourceLocation HAND_AXE = ResourceLocation.fromNamespaceAndPath("tconstruct", "hand_axe");

    @Shadow @Final private TinkerStationContainerWrapper inventoryWrapper;
    @Shadow @Nullable private LazyToolStack result;

    @Inject(method = "calcResult", at = @At("RETURN"), cancellable = true)
    private void tinkersOvergeared$applyPartQuality(@Nullable Player player,
                                                    CallbackInfoReturnable<ItemStack> cir) {
        ItemStack original = cir.getReturnValue();
        if (original.isEmpty() || !HAND_AXE.equals(BuiltInRegistries.ITEM.getKey(original.getItem()))) return;

        int sum = 0;
        boolean hasQuality = false;
        for (int i = 0; i < Math.min(3, inventoryWrapper.getInputCount()); i++) {
            String quality = MappedPartRecipe.getQuality(inventoryWrapper.getInput(i));
            if (quality != null) {
                hasQuality = true;
                sum += MappedPartRecipe.qualityValue(quality);
            }
        }
        if (!hasQuality) return;
        sum = MappedPartRecipe.applyUnpolishedPenalty(sum, inventoryWrapper);

        ItemStack stack = original.copy();
        CustomData current = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        CompoundTag tag = current == null ? new CompoundTag() : current.copyTag();
        if (tag.contains("tinkers_overgeared_quality_sum")) return;
        tag.putInt("tinkers_overgeared_quality_sum", sum);
        tag.putInt("tinkers_overgeared_quality_parts", 3);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(tag));
        MappedPartRecipe.applyOvergearedQuality(stack,
                Math.max(0, Math.min(4, Math.round(sum / 3.0f))));

        result = LazyToolStack.from(stack);
        cir.setReturnValue(stack);
    }
}
