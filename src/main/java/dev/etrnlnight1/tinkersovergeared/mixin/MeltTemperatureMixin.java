package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.heat.CastingTemperature;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.library.recipe.melting.IMeltingContainer;
import slimeknights.tconstruct.library.recipe.melting.IMeltingRecipe;
import slimeknights.tconstruct.smeltery.block.entity.module.MeltingModule;

@Mixin(MeltingModule.class)
abstract class MeltTemperatureMixin {
    @Shadow @Final private MantleBlockEntity parent;
    @Shadow private IMeltingRecipe lastRecipe;
    @Unique private int tinkersOvergeared$temperature;
    @Unique private static final String TINKERS_OVERGEARED_PENDING_HEAT = "tinkers_overgeared:pending_heat";

    // A completed melt can wait for tank space across a save. Its retry may run
    // in coolItem(), without a new heating tick or even any fuel in the controller.
    @Inject(method = "writeToTag", at = @At("RETURN"))
    private void tinkersOvergeared$saveHeat(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (tinkersOvergeared$temperature > 0 && ((MeltingModule)(Object)this).getCurrentTime() == MeltingModule.NO_SPACE)
            cir.getReturnValue().putInt(TINKERS_OVERGEARED_PENDING_HEAT, tinkersOvergeared$temperature);
    }

    @Inject(method = "readFromTag", at = @At("TAIL"))
    private void tinkersOvergeared$loadHeat(HolderLookup.Provider registries, CompoundTag tag, CallbackInfo ci) {
        tinkersOvergeared$temperature = tag.getInt(TINKERS_OVERGEARED_PENDING_HEAT);
    }

    @Inject(method = "heatItem", at = @At("HEAD"))
    private void tinkersOvergeared$rememberHeat(int temperature, int rate, CallbackInfo ci) {
        if (temperature > 0 && ((MeltingModule)(Object)this).getCurrentTime() != MeltingModule.NO_SPACE)
            tinkersOvergeared$temperature = temperature;
    }

    // Only the success branch clears the input. Record before it loses its material data.
    @Inject(method = "onItemFinishedHeating", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/smeltery/block/entity/module/MeltingModule;setStack(Lnet/minecraft/world/item/ItemStack;)V"))
    private void tinkersOvergeared$recordMelt(CallbackInfoReturnable<Boolean> cir) {
        if (lastRecipe != null && tinkersOvergeared$temperature > 0) {
            CastingTemperature.record(parent, lastRecipe.getOutput((IMeltingContainer)(Object)this),
                    tinkersOvergeared$temperature);
        }
        tinkersOvergeared$temperature = 0;
    }
}
