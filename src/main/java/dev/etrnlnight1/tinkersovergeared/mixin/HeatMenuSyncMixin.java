package dev.etrnlnight1.tinkersovergeared.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.etrnlnight1.tinkersovergeared.heat.HeatSettings;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.components.ModComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerMenu.class)
abstract class HeatMenuSyncMixin {
    // Overgeared ignores heated_time for stacking. Menu updates use the same
    // comparison, so a pickup or burnout can otherwise leave a stale client clock.
    @WrapOperation(method = {"synchronizeSlotToRemote", "synchronizeCarriedToRemote"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;matches(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean tinkersOvergeared$syncTimer(ItemStack first, ItemStack second, Operation<Boolean> matches) {
        if (!matches.call(first, second)) return false;
        if (first.isEmpty() || first == second) return true;
        var clock = ModComponents.HEATED_TIME.get();
        Long oldTime = first.get(clock);
        Long newTime = second.get(clock);
        if (oldTime == null || newTime == null) return oldTime == newTime;
        if (oldTime.equals(newTime)) return true;
        // Skip the per-tick timestamp changes during a pause. Sync once when cooling resumes.
        return HeatSettings.pausedInMenu((AbstractContainerMenu) (Object) this, second);
    }
}
