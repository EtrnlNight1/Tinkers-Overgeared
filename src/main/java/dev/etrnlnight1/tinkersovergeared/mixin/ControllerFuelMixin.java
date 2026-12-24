package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.tank.ConnectedTank;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.smeltery.block.entity.module.MultitankFuelModule;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Preserve the structure's physical tank list and its capability cache. Deduplicate only
 * the view used for fuel selection, GUI totals and simulated transfers. */
@Mixin(MultitankFuelModule.class)
abstract class ControllerFuelMixin {
    @Shadow private Map<BlockPos, IFluidHandler> getTankHandlers() { throw new AssertionError(); }
    @Shadow private BlockPos lastPos;

    // The gauge looks up the saved position and then iterates the same map.
    // Keep that exact port as its group's representative when tanks have merged.
    @Redirect(method = "getFuelInfo", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/smeltery/block/entity/module/MultitankFuelModule;getTankHandlers()Ljava/util/Map;"))
    private Map<BlockPos, IFluidHandler> tinkersOvergeared$gaugeTanks(MultitankFuelModule module) {
        return tinkersOvergeared$uniqueFuel(lastPos);
    }

    @Redirect(method = {"fill",
            "drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
            "drain(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;"
    }, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/smeltery/block/entity/module/MultitankFuelModule;getTankHandlers()Ljava/util/Map;"),
            require = 3)
    private Map<BlockPos, IFluidHandler> tinkersOvergeared$iterableTanks(MultitankFuelModule module) {
        return tinkersOvergeared$uniqueFuel(null);
    }

    @Redirect(method = {"getTank", "getTanks", "findFuel"}, at = @At(value = "INVOKE",
            target = "Ljava/util/function/Supplier;get()Ljava/lang/Object;"), require = 3)
    private Object tinkersOvergeared$logicalSlots(Supplier<List<BlockPos>> positions) {
        var physical = positions.get();
        if (physical.size() < 2) return physical;
        var logical = tinkersOvergeared$uniqueFuel(null);
        return logical.size() == physical.size() ? physical : List.copyOf(logical.keySet());
    }

    @Unique
    private Map<BlockPos, IFluidHandler> tinkersOvergeared$uniqueFuel(BlockPos preferred) {
        var handlers = getTankHandlers();
        if (handlers.size() < 2) return handlers;
        var seen = new HashSet<BlockPos>();
        if (preferred != null && handlers.get(preferred) instanceof ConnectedTank active)
            seen.add(active.origin());
        Map<BlockPos, IFluidHandler> result = null;
        for (var entry : handlers.entrySet()) {
            if (!entry.getKey().equals(preferred) && entry.getValue() instanceof ConnectedTank tank && !seen.add(tank.origin())) {
                if (result == null) result = new LinkedHashMap<>(handlers);
                result.remove(entry.getKey());
            }
        }
        return result == null ? handlers : result;
    }
}
