package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.util.ItemUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Overgeared can replace a cooled part with a fresh stack instead of calling removeHeat. */
@Pseudo
@Mixin(value = ItemUtils.class, remap = false)
abstract class CooledStackMixin {
    @Inject(method = "copyComponentsExceptHeated", at = @At("TAIL"), remap = false)
    private static void tinkersOvergeared$clearHeatData(ItemStack source, ItemStack target, CallbackInfo ci) {
        target.remove(TinkersOvergeared.COOLING_DURATION);
        target.remove(TinkersOvergeared.HEATED_SOURCE_ITEM);
    }
}
