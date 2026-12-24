package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.heat.CastingTemperature;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.smeltery.block.entity.FaucetBlockEntity;

@Mixin(FaucetBlockEntity.class)
abstract class FaucetTemperatureMixin {
    @Redirect(method = "pour", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int tinkersOvergeared$pour(IFluidHandler output, FluidStack fluid, IFluidHandler.FluidAction action) {
        int accepted = output.fill(fluid, action);
        if (accepted > 0 && action.execute()) CastingTemperature.pour((BlockEntity)(Object)this, fluid);
        return accepted;
    }
}
